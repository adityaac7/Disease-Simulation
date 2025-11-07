package DiseaseSimulation;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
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
}