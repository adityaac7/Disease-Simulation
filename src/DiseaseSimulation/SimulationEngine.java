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
 * Core engine that creates agents, advances the simulation, and exposes snapshots of state.
 * Thread-safe design using concurrent collections, atomics, and a task executor for agents.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Initialize or reset agents according to the configuration</li>
 *   <li>Start, pause, resume, and stop agent activity</li>
 *   <li>Track peak metrics and expose read-only statistics</li>
 *   <li>Log important lifecycle events via a provided logger</li>
 * </ul>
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

    /**
     * Constructs a simulation engine bound to a configuration and optional logger.
     *
     * @param config configuration parameters to drive the simulation
     * @param logger consumer for log messages; may be null to disable logging
     */
    public SimulationEngine(Configuration config, Consumer<String> logger) {
        this.config = config;
        this.logger = logger;
    }

    /**
     * Creates a fresh population of agents according to the placement strategy
     * and applies initial disease states. Any previous run is stopped and cleared.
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
     * Computes agent positions based on the configured placement strategy.
     *
     * @return list of positions as [x, y] pairs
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
     * Starts the simulation: creates or resets the executor and submits all agents as tasks.
     * Uses virtual threads for efficient scaling with many agents.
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

        // Set running flag AFTER executor is created but BEFORE submitting tasks
        running.set(true);

        // Submit all agents to the executor
        for (Agent agent : agents) {
            agentExecutor.submit(agent);
        }
        logEvent("Simulation started with " + agents.size() + " agents.");
    }

    /**
     * Requests a graceful shutdown of all agent tasks and stops the executor.
     * Falls back to a forced shutdown if agents do not terminate in time.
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
     * Produces a consistent snapshot of high-level statistics derived from current agent states.
     * Also updates peak sick metrics when a new maximum is observed.
     *
     * @return read-only statistics object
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

    /**
     * Pauses the simulation if it is currently running.
     * This is a cooperative pause; agents check engine state between actions.
     */
    public void pause() {
        if (paused.compareAndSet(false, true)) {
            logEvent("Simulation paused.");
        }
    }

    /**
     * Resumes the simulation if it is currently paused.
     */
    public void resume() {
        if (paused.compareAndSet(true, false)) {
            logEvent("Simulation resumed.");
        }
    }

    /**
     * @return true if the engine is paused
     */
    public boolean isPaused() {
        return paused.get();
    }

    /**
     * @return true if the engine has been started and not yet stopped
     */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Sets the speed multiplier used by agents to scale delays.
     *
     * @param multiplier positive value; values greater than 1 speed up the simulation
     */
    public void setSpeedMultiplier(double multiplier) {
        if (multiplier > 0) {
            this.speedMultiplier = multiplier;
        }
    }

    /**
     * @return current speed multiplier
     */
    public double getSpeedMultiplier() {
        return speedMultiplier;
    }

    /**
     * Forwards a log line to the configured logger, if any.
     *
     * @param event message to log
     */
    public void logEvent(String event) {
        if (logger != null) {
            logger.accept(event);
        }
    }

    /**
     * Returns a defensive copy of the agent list for thread-safe iteration by callers.
     *
     * @return copy of current agents
     */
    public List<Agent> getAgents() {
        return new ArrayList<>(agents); // Return a copy for thread safety
    }

    /**
     * @return immutable reference to the configuration used by this engine
     */
    public Configuration getConfig() {
        return config;
    }

    /**
     * @return epoch millis when the current run started, or zero if not started
     */
    public long getSimulationStartTime() {
        return simulationStartTime.get();
    }
}
