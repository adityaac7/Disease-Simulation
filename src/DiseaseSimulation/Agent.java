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
 * Each agent runs in its own thread and manages its state transitions,
 * movement, and interactions with other agents.
 */
public class Agent implements Runnable {

    // Time unit conversion constant (milliseconds per tick)
    private static final long MS_PER_TICK = 100L;

    private final int id;
    private final SimulationEngine simulation;
    private final Configuration config;
    private final Random random = new Random();

    // Thread-safe state management
    private final AtomicReference<StateSnapshot> stateSnapshot;

    // Thread-safe position (using volatile for simple double values)
    private volatile double x, y;

    // Limited capacity message queue to prevent memory issues
    private final BlockingQueue<Message> messageQueue = new LinkedBlockingQueue<>(100);

    // Track which agents this agent has infected (thread-safe)
    private final Set<Integer> infectedAgentIds = ConcurrentHashMap.newKeySet();

    // Shutdown flag
    private volatile boolean shouldStop = false;

    /**
     * Internal class to hold state and timing information atomically
     */
    private static class StateSnapshot {
        final State state;
        final long timeOfExposure;
        final long timeBecameSick;
        final long timeOfRecovery;
        final long timeOfDeath;

        StateSnapshot(State state, long timeOfExposure, long timeBecameSick,
                      long timeOfRecovery, long timeOfDeath) {
            this.state = state;
            this.timeOfExposure = timeOfExposure;
            this.timeBecameSick = timeBecameSick;
            this.timeOfRecovery = timeOfRecovery;
            this.timeOfDeath = timeOfDeath;
        }
    }

    public Agent(int id, double x, double y, State initialState, SimulationEngine simulation) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.simulation = simulation;
        this.config = simulation.getConfig();

        long startTime = simulation.getSimulationStartTime();
        this.stateSnapshot = new AtomicReference<>(
                new StateSnapshot(initialState, -1,
                        initialState == State.SICK ? startTime : -1, -1, -1)
        );
    }

    public void setInitialState(State state) {
        long startTime = simulation.getSimulationStartTime();
        stateSnapshot.set(new StateSnapshot(
                state,
                -1,
                state == State.SICK ? startTime : -1,
                -1,
                -1
        ));
    }

    /**
     * Request the agent to stop (graceful shutdown)
     */
    public void requestStop() {
        shouldStop = true;
    }

    @Override
    public void run() {
        try {
            while (!shouldStop && getCurrentState() != State.DEAD && !Thread.currentThread().isInterrupted()) {
                // Wait if paused
                while (simulation.isPaused() && !shouldStop) {
                    Thread.sleep(100);
                }

                if (shouldStop) break;

                // Process one message if available (non-blocking poll with timeout)
                Message message = messageQueue.poll(10, TimeUnit.MILLISECONDS);
                if (message != null) {
                    handleMessage(message);
                }

                updateStateByTime();
                performAction();

                if (config.movementEnabled) {
                    moveAgent();
                }

                // Calculate sleep time with speed multiplier
                double preciseSleepTime = config.moveDelay / simulation.getSpeedMultiplier();
                long sleepTime = (long) Math.max(0.0, preciseSleepTime);

                if (sleepTime > 0) {
                    Thread.sleep(sleepTime);
                } else {
                    // Yield to prevent CPU spinning at very high speeds
                    Thread.yield();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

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

    private void updateStateByTime() {
        long currentTime = System.currentTimeMillis();
        StateSnapshot current = stateSnapshot.get();

        // Transition from EXPOSED to SICK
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

        // Transition from SICK to IMMUNE or DEAD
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

    private void performAction() {
        if (getCurrentState() == State.SICK) {
            for (Agent other : simulation.getAgents()) {
                if (this != other && other.getCurrentState() == State.VULNERABLE) {
                    double distance = Math.hypot(this.x - other.x, this.y - other.y);

                    if (distance <= config.exposureDistance) {
                        // Check if we haven't infected this agent yet
                        if (infectedAgentIds.add(other.getId())) {
                            // Successfully added to set (wasn't there before)
                            other.sendMessage(new ExposureMessage());
                        }
                    }
                }
            }
        }
    }

    private void moveAgent() {
        double angle = random.nextDouble() * 2 * Math.PI;
        double dx = Math.cos(angle) * config.moveDistance;
        double dy = Math.sin(angle) * config.moveDistance;

        double newX = x + dx;
        double newY = y + dy;

        // Reflect at boundaries instead of clamping to prevent clustering
        if (newX < 0) {
            newX = -newX;
        } else if (newX > config.width) {
            newX = 2 * config.width - newX;
        }

        if (newY < 0) {
            newY = -newY;
        } else if (newY > config.height) {
            newY = 2 * config.height - newY;
        }

        // Final clamp in case reflection still goes out of bounds
        x = Math.max(0, Math.min(config.width, newX));
        y = Math.max(0, Math.min(config.height, newY));
    }

    public void sendMessage(Message message) {
        messageQueue.offer(message); // Non-blocking, returns false if queue is full
    }

    public int getId() {
        return id;
    }

    public State getCurrentState() {
        return stateSnapshot.get().state;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public int getInfectedCount() {
        return infectedAgentIds.size();
    }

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
}