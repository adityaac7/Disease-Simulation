package DiseaseSimulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class SimulationEngine {
    private final Configuration config;
    private final Random random = new Random();
    private final List<Agent> agents = new CopyOnWriteArrayList<>();
    private ExecutorService agentExecutor;
    private final Consumer<String> logger;

    private volatile boolean paused = false;
    private volatile double speedMultiplier = 1.0;

    private long simulationStartTime;
    private int peakSickCount = 0;
    private long peakSickTime = 0;

    public SimulationEngine(Configuration config, Consumer<String> logger) {
        this.config = config;
        this.logger = logger;
    }
    public void initialize() {
        logEvent("Initializing simulation...");
        agents.clear();
        peakSickCount = 0;

        List<double[]> positions = generatePositions();
        for (int i = 0; i < positions.size(); i++) {
            agents.add(new Agent(i, positions.get(i)[0], positions.get(i)[1], State.VULNERABLE, this));
        }

        List<Agent> shuffledAgents = new ArrayList<>(agents);
        Collections.shuffle(shuffledAgents);
        for (int i = 0; i < config.initialSick && i < shuffledAgents.size(); i++) {
            shuffledAgents.get(i).setInitialState(State.SICK);
        }
        for (int i = config.initialSick; i < config.initialSick + config.initialImmune && i < shuffledAgents.size(); i++) {
            shuffledAgents.get(i).setInitialState(State.IMMUNE);
        }
        logEvent("Initialization complete.");
    }
}