package DiseaseSimulation;

//Many SimulationEngine calls need to finish that to clean errors from this

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.Random;

public class Agent implements Runnable {

    private final int id;
    private final SimulationEngine simulation;
    private final Configuration config;
    private final Random random = new Random();

    private volatile State currentState;
    private volatile double x, y;

    private final BlockingQueue<Message> messageQueue = new LinkedBlockingQueue<>();
    private volatile boolean shouldStop = false;

    private long timeOfExposure = -1;
    private long timeBecameSick = -1;
    private long timeOfRecovery = -1;
    private long timeOfDeath = -1;
    private int infectedCount = 0;

    public Agent(int id, double x, double y, State initialState, SimulationEngine simulation) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.currentState = initialState;
        this.simulation = simulation;
        this.config = simulation.getConfig();
    }

    public void setInitialState(State state) {
        this.currentState = state;
        if (state == State.SICK) {
            this.timeBecameSick = simulation.getSimulationStartTime();
        }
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
        if (message instanceof ExposureMessage && currentState == State.VULNERABLE) {
            currentState = State.EXPOSED;
            timeOfExposure = System.currentTimeMillis();
            simulation.logEvent(String.format("Agent %d was exposed.", id));
        }
    }

    private void updateStateByTime() {
        long currentTime = System.currentTimeMillis();
        if (currentState == State.EXPOSED && (currentTime - timeOfExposure > config.incubationPeriod * 100L)) {
            currentState = State.SICK;
            timeBecameSick = currentTime;
            simulation.logEvent(String.format("Agent %d became sick.", id));
        }
        if (currentState == State.SICK && (timeBecameSick > 0) && (currentTime - timeBecameSick > config.sicknessTime * 100L)) {
            if (random.nextDouble() < config.recoveryProbability) {
                currentState = State.IMMUNE;
                timeOfRecovery = currentTime;
                simulation.logEvent(String.format("Agent %d recovered.", id));
            } else {
                currentState = State.DEAD;
                timeOfDeath = currentTime;
                simulation.logEvent(String.format("Agent %d died.", id));
            }
        }
    }

    private void performAction() {
        if (currentState == State.SICK) {
            for (Agent other : simulation.getAgents()) {
                if (this != other && other.getCurrentState() == State.VULNERABLE) {
                    if (Math.hypot(this.x - other.x, this.y - other.y) <= config.exposureDistance) {
                        if (other.messageQueue.isEmpty()) {
                            other.sendMessage(new ExposureMessage());
                            infectedCount++;
                        }
                    }
                }
            }
        }
    }

    private void moveAgent() {
        double angle = random.nextDouble() * 2 * Math.PI;
        x = Math.max(0, Math.min(config.width, x + Math.cos(angle) * config.moveDistance));
        y = Math.max(0, Math.min(config.height, y + Math.sin(angle) * config.moveDistance));
    }

    public void sendMessage(Message message) { messageQueue.offer(message); }
    public int getId() { return id; }
    public State getCurrentState() { return currentState; }
    public double getX() { return x; }
    public double getY() { return y; }

    public String getDetailedInfo() {
        StringBuilder info = new StringBuilder();
        info.append("Agent ID: ").append(id).append("\n");
        info.append("State: ").append(currentState).append("\n");
        info.append("Position: (").append(String.format("%.1f", x)).append(", ").append(String.format("%.1f", y)).append(")\n");
        if (timeOfExposure > 0) info.append("Exposed at: ").append(timeOfExposure).append("\n");
        if (timeBecameSick > 0) info.append("Became sick at: ").append(timeBecameSick).append("\n");
        if (timeOfRecovery > 0) info.append("Recovered at: ").append(timeOfRecovery).append("\n");
        if (timeOfDeath > 0) info.append("Died at: ").append(timeOfDeath).append("\n");
        if (currentState == State.SICK) info.append("Infected Others: ").append(infectedCount).append("\n");
        return info.toString();
    }
}
