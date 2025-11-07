package DiseaseSimulation;

public class SimulationStatistics {

    public final int totalInfections;
    public final int totalDeaths;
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

    public double getInfectionRate() {
        return totalPopulation > 0 ? (double) totalInfections / totalPopulation * 100 : 0;
    }

    public double getFatalityRate() {
        return totalInfections > 0 ? (double) totalDeaths / totalInfections * 100 : 0;
    }

}
