package DiseaseSimulation;

public class SimulationStatistics {

    public final int totalInfections;
    public final int totalDeaths;
    public final int totalRecoveries;
    public final int peakSickCount;
    public final double peakSickTime;
    public final int totalPopulation;

    /**
     * Creates a new statistics snapshot.
     *
     * @param totalInfections Total number of agents that have been infected (exposed or worse)
     * @param totalDeaths Total number of agents that have died
     * @param totalRecoveries Total number of agents that have recovered (immune)
     * @param peakSickCount Maximum number of sick agents at any point
     * @param peakSickTime Time (in seconds) when peak sick count occurred
     * @param totalPopulation Total number of agents in the simulation
     */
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

    /**
     * Calculates the infection rate as a percentage of the total population.
     * Returns 0.0 if the population is zero (edge case protection).
     *
     * @return Infection rate as a percentage (0-100)
     */
    public double getInfectionRate() {
        return totalPopulation > 0 ? (double) totalInfections / totalPopulation * 100 : 0;
    }

    /**
     * Calculates the case fatality rate as a percentage of infections.
     * Returns 0.0 if there are no infections (edge case protection).
     *
     * @return Case fatality rate as a percentage (0-100)
     */
    public double getFatalityRate() {
        return totalInfections > 0 ? (double) totalDeaths / totalInfections * 100 : 0;
    }


    /**
     * Calculates the recovery rate as a percentage of infections.
     * Returns 0.0 if there are no infections.
     *
     * @return Recovery rate as a percentage (0-100)
     */
    public double getRecoveryRate() {
        return totalInfections > 0 ? (double) totalRecoveries / totalInfections * 100.0 : 0.0;
    }

    /**
     * Returns the number of agents currently in an active state (exposed or sick).
     * Note: This is calculated from the total infections minus resolved cases.
     *
     * @return Number of currently active cases
     */
    public int getActiveCases() {
        return Math.max(0, totalInfections - totalRecoveries - totalDeaths);
    }

    @Override
    public String toString() {
        return String.format(
                "SimulationStatistics{" +
                        "population=%d, " +
                        "infections=%d (%.1f%%), " +
                        "deaths=%d (CFR=%.1f%%), " +
                        "recoveries=%d (%.1f%%), " +
                        "peakSick=%d at %.1fs}",
                totalPopulation,
                totalInfections, getInfectionRate(),
                totalDeaths, getFatalityRate(),
                totalRecoveries, getRecoveryRate(),
                peakSickCount, peakSickTime
        );
    }
}

