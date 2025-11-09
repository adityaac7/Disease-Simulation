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
    private List<double[]> generatePositions() {
        List<double[]> positions = new ArrayList<>();
        switch (config.placementStrategy) {
            case GRID:
                for (int r = 0; r < config.gridRows; r++) {
                    for (int c = 0; c < config.gridCols; c++) {
                        positions.add(new double[]{(c + 1.0) * config.width / (config.gridCols + 1.0), (r + 1.0) * config.height / (config.gridRows + 1.0)});
                    }
                }
                break;
            case SQUAREGRID:
                int side = (int) Math.ceil(Math.sqrt(config.agentCount));
                for (int i = 0; i < config.agentCount; i++) {
                    positions.add(new double[]{(i % side + 1.0) * config.width / (side + 1.0), (i / side + 1.0) * config.height / (side + 1.0)});
                }
                break;
            case RANDOMGRID:
                List<double[]> gridPoints = new ArrayList<>();
                for (int r = 0; r < config.gridRows; r++) {
                    for (int c = 0; c < config.gridCols; c++) {
                        gridPoints.add(new double[]{(c + 0.5) * config.width / config.gridCols, (r + 0.5) * config.height / config.gridRows});
                    }
                }
                Collections.shuffle(gridPoints);
                positions.addAll(gridPoints.subList(0, Math.min(config.agentCount, gridPoints.size())));
                break;
            case RANDOM:
            default:
                for (int i = 0; i < config.agentCount; i++) {
                    positions.add(new double[]{random.nextDouble() * config.width, random.nextDouble() * config.height});
                }
                break;
        }
        return positions;
    }
    public void start() {
        logEvent("Starting simulation...");
        simulationStartTime = System.currentTimeMillis();
        paused = false;
        agentExecutor = Executors.newVirtualThreadPerTaskExecutor();
        agents.forEach(agentExecutor::submit);
        agentExecutor.shutdown();
    }

    public void stop() {
        logEvent("Stopping simulation...");
        if (agentExecutor != null) {
            agentExecutor.shutdownNow();
            try {
                if (!agentExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                    logEvent("Warning: Some threads did not terminate gracefully.");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        logEvent("Simulation stopped.");
    }
    public SimulationStatistics getStatistics() {
        int totalInfections = 0, totalDeaths = 0, totalRecoveries = 0, currentSick = 0;
        for (Agent agent : agents) {
            State state = agent.getCurrentState();
            if (state != State.VULNERABLE) totalInfections++;
            if (state == State.SICK) currentSick++;
            else if (state == State.DEAD) totalDeaths++;
            else if (state == State.IMMUNE) totalRecoveries++;
        }
        if (currentSick > peakSickCount) {
            peakSickCount = currentSick;
            peakSickTime = System.currentTimeMillis() - simulationStartTime;
        }
        return new SimulationStatistics(totalInfections, totalDeaths, totalRecoveries, peakSickCount, peakSickTime / 1000.0, agents.size());
    }
    public void pause() { paused = true; logEvent("Simulation paused."); }
    public void resume() { paused = false; logEvent("Simulation resumed."); }
    public boolean isPaused() { return paused; }
    public void setSpeedMultiplier(double multiplier) { this.speedMultiplier = multiplier; }
    public double getSpeedMultiplier() { return speedMultiplier; }
    public void logEvent(String event) { logger.accept(event); }
    public List<Agent> getAgents() { return agents; }
    public Configuration getConfig() { return config; }
    public long getSimulationStartTime() {
        return simulationStartTime;
    }
}