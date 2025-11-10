package DiseaseSimulation;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents an individual agent in the disease simulation.
 * Each agent runs on its own thread and is responsible for:
 * - Tracking its disease state with an atomic snapshot
 * - Moving in a 2D world with wrap-around edges
 * - Interacting with nearby agents to transmit exposure
 * - Processing messages from a bounded queue
 * - Progressing disease state over time based on configuration
 */
public class Agent implements Runnable {

    /** Milliseconds per simulation tick used for time-based transitions. */
    private static final long MS_PER_TICK = 100L;

    /** Unique identifier of this agent. */
    private final int id;

    /** Owning simulation used for coordination and configuration access. */
    private final SimulationEngine simulation;

    /** Configuration values used by this agent. */
    private final Configuration config;

    /** Random source for movement and probabilistic outcomes. */
    private final Random random = new Random();

    /**
     * Atomically updated snapshot of disease state and timestamps.
     * All reads and writes of the agent's disease progression use this reference.
     */
    private final AtomicReference<StateSnapshot> stateSnapshot;

    /** X coordinate in the simulation world. */
    private volatile double x;

    /** Y coordinate in the simulation world. */
    private volatile double y;

    /**
     * Bounded mailbox for external messages (e.g., exposure).
     * Non-blocking send avoids back-pressure on senders.
     */
    private final BlockingQueue<Message> messageQueue = new LinkedBlockingQueue<>(100);

    /**
     * Thread-safe set of agent IDs that this agent has exposed.
     * Used to avoid re-exposing the same agent.
     */
    private final Set<Integer> infectedAgentIds = ConcurrentHashMap.newKeySet();

    /** Cooperative shutdown flag for the agent's thread loop. */
    private volatile boolean shouldStop = false;

    /**
     * Immutable snapshot of disease state and timestamps.
     * Instances are swapped atomically to avoid partial updates.
     */
    private static class StateSnapshot {
        /** Current disease state. */
        final State state;
        /** Time when agent became exposed, or -1 if never. */
        final long timeOfExposure;
        /** Time when agent became sick, or -1 if never. */
        final long timeBecameSick;
        /** Time when agent recovered, or -1 if never. */
        final long timeOfRecovery;
        /** Time when agent died, or -1 if never. */
        final long timeOfDeath;

        /**
         * Creates a new immutable snapshot.
         *
         * @param state           current disease state
         * @param timeOfExposure  epoch ms of exposure, or -1
         * @param timeBecameSick  epoch ms became sick, or -1
         * @param timeOfRecovery  epoch ms recovered, or -1
         * @param timeOfDeath     epoch ms died, or -1
         */
        StateSnapshot(State state, long timeOfExposure, long timeBecameSick,
                      long timeOfRecovery, long timeOfDeath) {
            this.state = state;
            this.timeOfExposure = timeOfExposure;
            this.timeBecameSick = timeBecameSick;
            this.timeOfRecovery = timeOfRecovery;
            this.timeOfDeath = timeOfDeath;
        }
    }

    /**
     * Constructs a new agent.
     *
     * @param id            unique identifier for this agent
     * @param x             initial X coordinate
     * @param y             initial Y coordinate
     * @param initialState  initial disease state
     * @param simulation    owning simulation instance
     */
    public Agent(int id, double x, double y, State initialState, SimulationEngine simulation) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.simulation = simulation;
        this.config = simulation.getConfig();

        this.stateSnapshot = new AtomicReference<>(
                new StateSnapshot(initialState, -1, -1, -1, -1)
        );
    }

    /**
     * Sets the initial disease state for this agent.
     * Resets timestamp fields to unset values (-1).
     *
     * @param state the initial disease state
     */
    public void setInitialState(State state) {
        long startTime = simulation.getSimulationStartTime();
        stateSnapshot.set(new StateSnapshot(
                state,
                -1, -1, -1, -1
        ));
    }

    /**
     * Requests the agent's thread to stop gracefully.
     * The main loop checks the flag between actions.
     */
    public void requestStop() {
        shouldStop = true;
    }

    /**
     * Main loop for the agent's thread.
     * Per iteration:
     * 1) Respect simulation pause state
     * 2) Process at most one queued message
     * 3) Advance disease state by elapsed time
     * 4) Attempt exposure of nearby vulnerable agents if sick
     * 5) Move if movement is enabled
     * 6) Sleep according to configured delay and speed multiplier
     * Terminates on stop request, interruption, or death.
     */
    @Override
    public void run() {
        try {
            StateSnapshot current = stateSnapshot.get();
            if (current.state == State.SICK && current.timeBecameSick == -1) {
                long startTime = System.currentTimeMillis();
                stateSnapshot.set(new StateSnapshot(
                        State.SICK, -1, startTime, -1, -1
                ));
            }

            while (!shouldStop && getCurrentState() != State.DEAD && !Thread.currentThread().isInterrupted()) {
                while (simulation.isPaused() && !shouldStop) {
                    Thread.sleep(100);
                }

                if (shouldStop) break;

                Message message = messageQueue.poll(10, TimeUnit.MILLISECONDS);
                if (message != null) {
                    handleMessage(message);
                }

                updateStateByTime();
                performAction();

                if (config.movementEnabled) {
                    moveAgent();
                }

                double preciseSleepTime = config.moveDelay / simulation.getSpeedMultiplier();
                long sleepTime = (long) Math.max(0.0, preciseSleepTime);

                if (sleepTime > 0) {
                    Thread.sleep(sleepTime);
                } else {
                    Thread.yield();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Handles one message addressed to this agent.
     * Currently supports ExposureMessage for transitioning from VULNERABLE to EXPOSED.
     *
     * @param message the message to process
     */
    private void handleMessage(Message message) {
        if (message instanceof ExposureMessage && getCurrentState() == State.VULNERABLE) {
            long currentTime = System.currentTimeMillis();
            StateSnapshot current = stateSnapshot.get();
            stateSnapshot.set(new StateSnapshot(
                    State.EXPOSED,
                    currentTime,
                    current.timeBecameSick,
                    current.timeOfRecovery,
                    current.timeOfDeath
            ));
            simulation.logEvent(String.format("Agent %d was exposed.", id));
        }
    }

    /**
     * Advances the disease state based on elapsed real time and configuration.
     * - EXPOSED to SICK after the incubation period
     * - SICK to IMMUNE with recoveryProbability; otherwise SICK to DEAD
     * Timestamps are recorded at each transition.
     */
    private void updateStateByTime() {
        long currentTime = System.currentTimeMillis();
        StateSnapshot current = stateSnapshot.get();

        if (current.state == State.EXPOSED &&
                current.timeOfExposure > 0 &&
                (currentTime - current.timeOfExposure > config.incubationPeriod * MS_PER_TICK)) {

            stateSnapshot.set(new StateSnapshot(
                    State.SICK,
                    current.timeOfExposure,
                    currentTime,
                    current.timeOfRecovery,
                    current.timeOfDeath
            ));
            simulation.logEvent(String.format("Agent %d became sick.", id));
        }

        if (current.state == State.SICK &&
                current.timeBecameSick > 0 &&
                (currentTime - current.timeBecameSick > config.sicknessTime * MS_PER_TICK)) {

            if (random.nextDouble() < config.recoveryProbability) {
                stateSnapshot.set(new StateSnapshot(
                        State.IMMUNE,
                        current.timeOfExposure,
                        current.timeBecameSick,
                        currentTime,
                        current.timeOfDeath
                ));
                simulation.logEvent(String.format("Agent %d recovered.", id));
            } else {
                stateSnapshot.set(new StateSnapshot(
                        State.DEAD,
                        current.timeOfExposure,
                        current.timeBecameSick,
                        current.timeOfRecovery,
                        currentTime
                ));
                simulation.logEvent(String.format("Agent %d died.", id));
            }
        }
    }

    /**
     * Performs per-step actions based on the current state.
     * If this agent is SICK, it attempts to expose nearby VULNERABLE agents
     * within the configured exposure distance. Each target is exposed at most once.
     */
    private void performAction() {
        if (getCurrentState() == State.SICK) {
            for (Agent other : simulation.getAgents()) {
                if (this != other && other.getCurrentState() == State.VULNERABLE) {
                    double distance = Math.hypot(this.x - other.x, this.y - other.y);

                    if (distance <= config.exposureDistance) {
                        if (infectedAgentIds.add(other.getId())) {
                            other.sendMessage(new ExposureMessage());
                        }
                    }
                }
            }
        }
    }

    /**
     * Moves the agent by a random step and wraps around world boundaries.
     * Step size and world size come from the configuration.
     */
    private void moveAgent() {
        double angle = random.nextDouble() * 2 * Math.PI;
        double dx = Math.cos(angle) * config.moveDistance;
        double dy = Math.sin(angle) * config.moveDistance;

        double newX = x + dx;
        double newY = y + dy;

        while (newX < 0) {
            newX += config.width;
        }
        while (newX > config.width) {
            newX -= config.width;
        }

        while (newY < 0) {
            newY += config.height;
        }
        while (newY > config.height) {
            newY -= config.height;
        }

        x = newX;
        y = newY;
    }

    /**
     * Enqueues a message to this agent's mailbox.
     * Non-blocking; returns false if the queue is full.
     *
     * @param message the message to deliver
     * @return true if accepted, false if the queue was full
     */
    public void sendMessage(Message message) {
        messageQueue.offer(message);
    }

    /** @return this agent's unique identifier */
    public int getId() {
        return id;
    }

    /** @return the current disease state of this agent */
    public State getCurrentState() {
        return stateSnapshot.get().state;
    }

    /** @return the current X coordinate */
    public double getX() {
        return x;
    }

    /** @return the current Y coordinate */
    public double getY() {
        return y;
    }

    /** @return number of distinct other agents this agent has exposed */
    public int getInfectedCount() {
        return infectedAgentIds.size();
    }

    /**
     * Builds a multi-line, human-readable summary of this agent's state,
     * position, and key timestamps when available.
     *
     * @return a formatted string describing the agent
     */
    public String getDetailedInfo() {
        StateSnapshot snapshot = stateSnapshot.get();
        StringBuilder info = new StringBuilder();
        info.append("Agent ID: ").append(id).append("\n");
        info.append("State: ").append(snapshot.state).append("\n");
        info.append("Position: (").append(String.format("%.1f", x))
                .append(", ").append(String.format("%.1f", y)).append(")\n");

        if (snapshot.timeOfExposure > 0) {
            info.append("Exposed at: ").append(snapshot.timeOfExposure).append(" ms\n");
        }
        if (snapshot.timeBecameSick > 0) {
            info.append("Became sick at: ").append(snapshot.timeBecameSick).append(" ms\n");
        }
        if (snapshot.timeOfRecovery > 0) {
            info.append("Recovered at: ").append(snapshot.timeOfRecovery).append(" ms\n");
        }
        if (snapshot.timeOfDeath > 0) {
            info.append("Died at: ").append(snapshot.timeOfDeath).append(" ms\n");
        }
        if (snapshot.state == State.SICK || snapshot.state == State.IMMUNE || snapshot.state == State.DEAD) {
            info.append("Infected Others: ").append(infectedAgentIds.size()).append("\n");
        }

        return info.toString();
    }

    /**
     * Resets transient agent state for a fresh run.
     * Clears messages, clears the infection record, and unsets the stop flag.
     * Does not change position or disease snapshot.
     */
    public void reset() {
        shouldStop = false;
        messageQueue.clear();
        infectedAgentIds.clear();
    }
}
