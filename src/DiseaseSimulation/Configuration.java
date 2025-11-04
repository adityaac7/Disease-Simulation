package DiseaseSimulation;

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
    public int moveDelay = 10; // Default delay for movement

    @Override
    public String toString() {
        return "Configuration Details:\n" +
                String.format("\t- Area Dimensions: %d x %d\n", width, height) +
                String.format("\t- Agent Placement: %s (Count: %d)\n", placementStrategy, agentCount) +
                String.format("\t- Disease - Exposure Distance: %d\n", exposureDistance) +
                String.format("\t- Disease - Incubation Period: %d ticks\n", incubationPeriod) +
                String.format("\t- Disease - Sickness Time: %d ticks\n", sicknessTime) +
                String.format("\t- Disease - Recovery Probability: %.2f\n", recoveryProbability) +
                String.format("\t- Initial State - Sick: %d\n", initialSick) +
                String.format("\t- Initial State - Immune: %d\n", initialImmune) +
                String.format("\t- Movement Enabled: %s", movementEnabled);
    }
}
