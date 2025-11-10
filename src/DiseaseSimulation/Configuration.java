package DiseaseSimulation;

/**
 * Configuration class for the disease simulation.
 * Contains all simulation parameters with comprehensive validation.
 *  Added validation method to prevent invalid configurations
 */
public class Configuration {
    // Simulation Area Dimensions
    public int width = 200;
    public int height = 200;

    // Disease Parameters
    public int exposureDistance = 20;
    public int incubationPeriod = 5;
    public int sicknessTime = 10;
    public double recoveryProbability = 0.95;

    // Agent Population and Placement
    public enum PlacementStrategy { GRID, SQUAREGRID, RANDOM, RANDOMGRID }
    public PlacementStrategy placementStrategy = PlacementStrategy.RANDOM;
    public int agentCount = 100;
    public int gridRows = 10;
    public int gridCols = 10;

    // Initial States
    public int initialSick = 1;
    public int initialImmune = 0;

    // Agent Movement (Optional Feature)
    public boolean movementEnabled = false;
    public int moveDistance = 0;
    public int moveDelay = 10; // Default delay for movement in milliseconds

    /**
     * Validates the configuration parameters.
     * @throws IllegalArgumentException if any parameter is invalid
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