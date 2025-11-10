package DiseaseSimulation;

/**
 * Holds all parameters for the disease simulation and provides validation.
 * Fields are initialized with sensible defaults and can be overridden
 * by a parser or caller before running the simulation.
 * <p>
 * Call validate() after setting fields to ensure the configuration is consistent.
 */
public class Configuration {
    // Simulation Area Dimensions
    /** Width of the simulation area in world units. Must be positive and not exceed 10000. */
    public int width = 200;
    /** Height of the simulation area in world units. Must be positive and not exceed 10000. */
    public int height = 200;

    // Disease Parameters
    /** Distance within which exposure can occur. Must be non-negative and not exceed min(width, height). */
    public int exposureDistance = 20;
    /** Incubation period in ticks before a newly exposed agent becomes sick. Must be non-negative. */
    public int incubationPeriod = 5;
    /** Sickness duration in ticks. Must be positive. */
    public int sicknessTime = 10;
    /** Probability that a sick agent recovers instead of dying. Must be between 0 and 1 inclusive. */
    public double recoveryProbability = 0.95;

    // Agent Population and Placement
    /**
     * Placement strategy for creating or arranging agents.
     * GRID: rows * cols must equal agentCount.
     * SQUAREGRID: uses agentCount to form a near-square layout internally (parser-dependent).
     * RANDOM: positions are chosen uniformly at random.
     * RANDOMGRID: agents are placed on a rows by cols grid; agentCount cannot exceed rows * cols.
     */
    public enum PlacementStrategy { GRID, SQUAREGRID, RANDOM, RANDOMGRID }

    /** Strategy used to place agents in the world. */
    public PlacementStrategy placementStrategy = PlacementStrategy.RANDOM;
    /** Total number of agents to create. Must be positive and not exceed 100000. */
    public int agentCount = 100;
    /** Number of grid rows used by GRID or RANDOMGRID strategies. Must be positive if used. */
    public int gridRows = 10;
    /** Number of grid columns used by GRID or RANDOMGRID strategies. Must be positive if used. */
    public int gridCols = 10;

    // Initial States
    /** Number of agents that start sick. Must be non-negative and at least one overall. */
    public int initialSick = 1;
    /** Number of agents that start immune. Must be non-negative. */
    public int initialImmune = 0;

    // Agent Movement (Optional Feature)
    /** Enables random movement for agents if true. */
    public boolean movementEnabled = false;
    /** Movement step distance per update when movement is enabled. Must be non-negative. */
    public int moveDistance = 0;
    /** Delay in milliseconds between movement updates. Must be at least 1 when movement is enabled. */
    public int moveDelay = 10;

    /**
     * Validates all configuration parameters and throws an exception if any are invalid.
     *
     * @throws IllegalArgumentException if a field value violates constraints or is inconsistent
     */
    public void validate() throws IllegalArgumentException {
        // Validate dimensions
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException(
                    String.format("Dimensions must be positive: width=%d, height=%d", width, height));
        }

        if (width > 10000 || height > 10000) {
            throw new IllegalArgumentException(
                    String.format("Dimensions too large (max 10000): width=%d, height=%d", width, height));
        }

        // Validate disease parameters
        if (exposureDistance < 0) {
            throw new IllegalArgumentException(
                    "Exposure distance cannot be negative: " + exposureDistance);
        }

        if (exposureDistance > Math.min(width, height)) {
            throw new IllegalArgumentException(
                    String.format("Exposure distance (%d) exceeds simulation dimensions", exposureDistance));
        }

        if (incubationPeriod < 0) {
            throw new IllegalArgumentException(
                    "Incubation period cannot be negative: " + incubationPeriod);
        }

        if (sicknessTime <= 0) {
            throw new IllegalArgumentException(
                    "Sickness time must be positive: " + sicknessTime);
        }

        if (recoveryProbability < 0.0 || recoveryProbability > 1.0) {
            throw new IllegalArgumentException(
                    String.format("Recovery probability must be between 0 and 1: %.2f", recoveryProbability));
        }

        // Validate agent count
        if (agentCount <= 0) {
            throw new IllegalArgumentException(
                    "Agent count must be positive: " + agentCount);
        }

        if (agentCount > 100000) {
            throw new IllegalArgumentException(
                    "Agent count too large (max 100000): " + agentCount);
        }

        // Validate grid parameters
        if (placementStrategy == PlacementStrategy.GRID ||
                placementStrategy == PlacementStrategy.RANDOMGRID) {
            if (gridRows <= 0 || gridCols <= 0) {
                throw new IllegalArgumentException(
                        String.format("Grid dimensions must be positive: rows=%d, cols=%d", gridRows, gridCols));
            }

            if (placementStrategy == PlacementStrategy.GRID && gridRows * gridCols != agentCount) {
                throw new IllegalArgumentException(
                        String.format("For GRID placement, rows * cols (%d * %d = %d) must equal agent count (%d)",
                                gridRows, gridCols, gridRows * gridCols, agentCount));
            }

            if (placementStrategy == PlacementStrategy.RANDOMGRID && agentCount > gridRows * gridCols) {
                throw new IllegalArgumentException(
                        String.format("For RANDOMGRID, agent count (%d) cannot exceed grid capacity (%d * %d = %d)",
                                agentCount, gridRows, gridCols, gridRows * gridCols));
            }
        }

        // Validate initial states
        if (initialSick < 0) {
            throw new IllegalArgumentException(
                    "Initial sick count cannot be negative: " + initialSick);
        }

        if (initialImmune < 0) {
            throw new IllegalArgumentException(
                    "Initial immune count cannot be negative: " + initialImmune);
        }

        if (initialSick + initialImmune > agentCount) {
            throw new IllegalArgumentException(
                    String.format("Initial states (%d sick + %d immune = %d) exceed agent count (%d)",
                            initialSick, initialImmune, initialSick + initialImmune, agentCount));
        }

        if (initialSick == 0) {
            throw new IllegalArgumentException(
                    "At least one agent must start sick for the simulation to run");
        }

        // Validate movement parameters
        if (movementEnabled) {
            if (moveDistance < 0) {
                throw new IllegalArgumentException(
                        "Move distance cannot be negative: " + moveDistance);
            }

            if (moveDelay < 0) {
                throw new IllegalArgumentException(
                        "Move delay cannot be negative: " + moveDelay);
            }

            if (moveDelay == 0) {
                throw new IllegalArgumentException(
                        "Move delay must be at least 1ms to prevent CPU spinning");
            }
        }
    }

    /**
     * Builds a multi-line description of all configuration parameters and values.
     *
     * @return human-readable summary of this configuration
     */
    @Override
    public String toString() {
        return "Configuration Details:\n" +
                String.format("\t- Area Dimensions: %d x %d\n", width, height) +
                String.format("\t- Agent Placement: %s (Count: %d)\n", placementStrategy, agentCount) +
                String.format("\t- Disease - Exposure Distance: %d\n", exposureDistance) +
                String.format("\t- Disease - Incubation Period: %d ticks (%.1f seconds)\n",
                        incubationPeriod, incubationPeriod * 0.1) +
                String.format("\t- Disease - Sickness Time: %d ticks (%.1f seconds)\n",
                        sicknessTime, sicknessTime * 0.1) +
                String.format("\t- Disease - Recovery Probability: %.2f\n", recoveryProbability) +
                String.format("\t- Initial State - Sick: %d\n", initialSick) +
                String.format("\t- Initial State - Immune: %d\n", initialImmune) +
                String.format("\t- Movement Enabled: %s", movementEnabled) +
                (movementEnabled ? String.format(" (Distance: %d, Delay: %d ms)", moveDistance, moveDelay) : "");
    }
}
