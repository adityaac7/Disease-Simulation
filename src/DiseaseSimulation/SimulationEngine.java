package DiseaseSimulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * The main simulation engine that manages all agents and coordinates the simulation.
 * Thread-safe implementation with proper synchronization.
 */
public class SimulationEngine {
    private final Configuration config;
    private final Random random = new Random();
    private final List<Agent> agents = new CopyOnWriteArrayList<>();
    private ExecutorService agentExecutor;
    private final Consumer<String> logger;

    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile double speedMultiplier = 1.0;

    private final AtomicLong simulationStartTime = new AtomicLong(0);
    private final AtomicInteger peakSickCount = new AtomicInteger(0);
    private final AtomicLong peakSickTime = new AtomicLong(0);

    public SimulationEngine(Configuration config, Consumer<String> logger) {
        this.config = config;
        this.logger = logger;
    }

    /**
     * Initializes or resets the simulation with agents placed according to configuration.
     */
    public void initialize() {
        logEvent("Initializing simulation...");

        if (running.get()) {
            logEvent("Stopping previous simulation before reinitializing...");
            stop();
        }

        for (Agent agent : agents) {
            agent.reset();
        }

        // Clear previous simulation state
        agents.clear();
        peakSickCount.set(0);
        peakSickTime.set(0);
        running.set(false);
        paused.set(false);

        // Generate positions based on placement strategy
        List<double[]> positions = generatePositions();

        // Create agents at those positions
        for (int i = 0; i < positions.size(); i++) {
            agents.add(new Agent(i, positions.get(i)[0], positions.get(i)[1],
                    State.VULNERABLE, this));
        }

        // Randomly assign initial states
        List<Agent> shuffledAgents = new ArrayList<>(agents);
        Collections.shuffle(shuffledAgents);

        int index = 0;

        // Set initial sick agents
        for (int i = 0; i < config.initialSick && index < shuffledAgents.size(); i++, index++) {
            shuffledAgents.get(index).setInitialState(State.SICK);
        }

        // Set initial immune agents
        for (int i = 0; i < config.initialImmune && index < shuffledAgents.size(); i++, index++) {
            shuffledAgents.get(index).setInitialState(State.IMMUNE);
        }

        logEvent(String.format("Initialization complete. %d agents created (%d sick, %d immune, %d vulnerable).",
                agents.size(), config.initialSick, config.initialImmune,
                agents.size() - config.initialSick - config.initialImmune));
    }

    /**
     * Generates agent positions based on the configured placement strategy.
     */
    private List<double[]> generatePositions() {
        List<double[]> positions = new ArrayList<>();

        switch (config.placementStrategy) {
            case GRID:
                // Evenly spaced grid
                for (int r = 0; r < config.gridRows; r++) {
                    for (int c = 0; c < config.gridCols; c++) {
                        double x = (c + 1.0) * config.width / (config.gridCols + 1.0);
                        double y = (r + 1.0) * config.height / (config.gridRows + 1.0);
                        positions.add(new double[]{x, y});
                    }
                }
                break;

            case SQUAREGRID:
                // Square grid that fits the agent count
                int side = (int) Math.ceil(Math.sqrt(config.agentCount));
                for (int i = 0; i < config.agentCount; i++) {
                    double x = (i % side + 1.0) * config.width / (side + 1.0);
                    double y = (i / side + 1.0) * config.height / (side + 1.0);
                    positions.add(new double[]{x, y});
                }
                break;

            case RANDOMGRID:
                // Random selection from grid points
                List<double[]> gridPoints = new ArrayList<>();
                for (int r = 0; r < config.gridRows; r++) {
                    for (int c = 0; c < config.gridCols; c++) {
                        double x = (c + 0.5) * config.width / config.gridCols;
                        double y = (r + 0.5) * config.height / config.gridRows;
                        gridPoints.add(new double[]{x, y});
                    }
                }
                Collections.shuffle(gridPoints, random);
                positions.addAll(gridPoints.subList(0, Math.min(config.agentCount, gridPoints.size())));
                break;

            case RANDOM:
            default:
                // Completely random placement
                for (int i = 0; i < config.agentCount; i++) {
                    double x = random.nextDouble() * config.width;
                    double y = random.nextDouble() * config.height;
                    positions.add(new double[]{x, y});
                }
                break;
        }

        return positions;
    }

    /**
     * Starts the simulation by launching all agent threads.
     */
    public void start() {
        if (running.get()) {
            logEvent("Warning: Simulation is already running.");
            return;
        }

        logEvent("Starting simulation...");
        simulationStartTime.set(System.currentTimeMillis());
        paused.set(false);

        // Create new executor only if previous one is null or terminated
        if (agentExecutor != null && !agentExecutor.isTerminated()) {
            logEvent("Warning: Previous executor still active. Forcing shutdown...");
            agentExecutor.shutdownNow();
            try {
                agentExecutor.awaitTermination(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // Use virtual threads for better performance with many agents
        agentExecutor = Executors.newVirtualThreadPerTaskExecutor();

        //Set running flag AFTER executor is created but BEFORE submitting tasks
        running.set(true);

        // Submit all agents to the executor
        for (Agent agent : agents) {
            agentExecutor.submit(agent);
        }
        logEvent("Simulation started with " + agents.size() + " agents.");
    }

    /**
     * Stops the simulation gracefully by requesting all agents to stop.
     */
    public void stop() {
        if (!running.get()) {
            return;
        }

        logEvent("Stopping simulation...");
        running.set(false);

        // Request all agents to stop gracefully
        for (Agent agent : agents) {
            agent.requestStop();
        }

        if (agentExecutor != null) {
            agentExecutor.shutdown();
            try {
                // Wait for agents to finish gracefully
                if (!agentExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                    logEvent("Warning: Graceful shutdown timeout. Forcing shutdown...");
                    agentExecutor.shutdownNow();

                    // Wait a bit more for forced shutdown
                    if (!agentExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                        logEvent("Error: Some threads did not terminate.");
                    }
                }
            } catch (InterruptedException e) {
                logEvent("Error: Shutdown interrupted.");
                agentExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        logEvent("Simulation stopped.");
    }

    /**
     * Returns thread-safe simulation statistics.
     * Creates a consistent snapshot of the current state.
     */
    public SimulationStatistics getStatistics() {
        // Take a snapshot of current state counts
        int totalInfections = 0;
        int totalDeaths = 0;
        int totalRecoveries = 0;
        int currentSick = 0;

        // Create a snapshot list to avoid iterating during modifications
        List<Agent> snapshot = new ArrayList<>(agents);

        for (Agent agent : snapshot) {
            State state = agent.getCurrentState();

            // Count infections (anyone who is not vulnerable)
            if (state != State.VULNERABLE) {
                totalInfections++;
            }

            // Count current states
            switch (state) {
                case SICK:
                    currentSick++;
                    break;
                case DEAD:
                    totalDeaths++;
                    break;
                case IMMUNE:
                    totalRecoveries++;
                    break;
            }
        }

        // Update peak sick count if necessary (thread-safe)
        int currentPeak = peakSickCount.get();
        if (currentSick > currentPeak) {
            if (peakSickCount.compareAndSet(currentPeak, currentSick)) {
                long elapsed = System.currentTimeMillis() - simulationStartTime.get();
                peakSickTime.set(elapsed);
            }
        }

        return new SimulationStatistics(
                totalInfections,
                totalDeaths,
                totalRecoveries,
                peakSickCount.get(),
                peakSickTime.get() / 1000.0,
                agents.size()
        );
    }

    public void pause() {
        if (paused.compareAndSet(false, true)) {
            logEvent("Simulation paused.");
        }
    }

    public void resume() {
        if (paused.compareAndSet(true, false)) {
            logEvent("Simulation resumed.");
        }
    }

    public boolean isPaused() {
        return paused.get();
    }

    public boolean isRunning() {
        return running.get();
    }

    public void setSpeedMultiplier(double multiplier) {
        if (multiplier > 0) {
            this.speedMultiplier = multiplier;
        }
    }

    public double getSpeedMultiplier() {
        return speedMultiplier;
    }

    public void logEvent(String event) {
        if (logger != null) {
            logger.accept(event);
        }
    }

    public List<Agent> getAgents() {
        return new ArrayList<>(agents); // Return a copy for thread safety
    }

    public Configuration getConfig() {
        return config;
    }

    public long getSimulationStartTime() {
        return simulationStartTime.get();
    }
}
