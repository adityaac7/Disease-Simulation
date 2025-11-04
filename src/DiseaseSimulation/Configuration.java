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
}
