package DiseaseSimulation;

public class SimulationStatistics {

    public final int totalInfections;
    public final int totalDeaths;git
    public final int totalRecoveries;
    public final int peakSickCount;
    public final double peakSickTime;
    public final int totalPopulation;

    public SimulationStatistics(int totalInfections,
                                int totalDeaths, int totalRecoveries, int peakSickCount,
                                double peakSickTime, int totalPopulation) {
        this.totalInfections = totalInfections;
        this.totalDeaths = totalDeaths;
        this.totalRecoveries = totalRecoveries;
        this.peakSickCount = peakSickCount;
        this.peakSickTime = peakSickTime;
        this.totalPopulation = totalPopulation;
    }
}
