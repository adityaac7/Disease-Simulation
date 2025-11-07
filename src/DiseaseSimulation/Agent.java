package DiseaseSimulation;

//Many SimulationEngine calls need to finish that to clean errors from this

public class Agent implements Runnable {

    private final int id;
    private final SimulationEngine simulation;
    private final Configuration config;
    private volatile State currentState;
    private volatile double x, y;

    public Agent(int id, double x, double y, State initialState, SimulationEngine simulation) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.currentState = initialState;
        this.simulation = simulation;
        this.config = simulation.getConfig();
    }

    public void run() {}
}
