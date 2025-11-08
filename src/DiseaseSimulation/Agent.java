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
            this.timeBecameSick = System.currentTimeMillis();
        }
    }

    public void run() {}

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


}
