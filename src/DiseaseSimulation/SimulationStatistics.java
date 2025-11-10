package DiseaseSimulation;

/**
 * Immutable snapshot of high-level metrics for a simulation run.
 * Values are computed by the engine at a point in time and do not change.
 * <p>
 * Metrics include cumulative counts (infections, deaths, recoveries),
 * peak simultaneous sick load and its timestamp, and the total population size.
 * Helper methods provide common ratios such as infection rate, case fatality rate,
 * recovery rate, and an estimate of currently active cases.
 */
public class SimulationStatistics {

    /** Cumulative number of agents that have ever been infected (exposed or worse). */
    public final int totalInfections;
    /** Cumulative number of agents that have died. */
    public final int totalDeaths;
    /** Cumulative number of agents that have recovered. */
    public final int totalRecoveries;
    /** Maximum number of sick agents observed at any single time. */
    public final int peakSickCount;
    /** Time in seconds since run start when peakSickCount was observed. */
    public final double peakSickTime;
    /** Total number of agents participating in the simulation. */
    public final int totalPopulation;

    /**
     * Creates a new statistics snapshot.
     *
     * @param totalInfections total number of agents that have been infected (exposed or worse)
     * @param totalDeaths total number of agents that have died
     * @param totalRecoveries total number of agents that have recovered (immune)
     * @param peakSickCount maximum number of sick agents at any point
     * @param peakSickTime time in seconds when peak sick count occurred
     * @param totalPopulation total number of agents in the simulation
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
     * Returns 0.0 if the population is zero.
     *
     * @return infection rate as a percentage in the range 0 to 100
     */
    public double getInfectionRate() {
        return totalPopulation > 0 ? (double) totalInfections / totalPopulation * 100 : 0;
    }

    /**
     * Calculates the case fatality rate as a percentage of infections.
     * Returns 0.0 if there are no infections.
     *
     * @return case fatality rate as a percentage in the range 0 to 100
     */
    public double getFatalityRate() {
        return totalInfections > 0 ? (double) totalDeaths / totalInfections * 100 : 0;
    }

    /**
     * Calculates the recovery rate as a percentage of infections.
     * Returns 0.0 if there are no infections.
     *
     * @return recovery rate as a percentage in the range 0 to 100
     */
    public double getRecoveryRate() {
        return totalInfections > 0 ? (double) totalRecoveries / totalInfections * 100.0 : 0.0;
    }

    /**
     * Estimates the number of currently active cases (exposed or sick) by subtracting
     * resolved outcomes (recoveries and deaths) from total infections.
     *
     * @return non-negative count of active cases
     */
    public int getActiveCases() {
        return Math.max(0, totalInfections - totalRecoveries - totalDeaths);
    }

    /**
     * Builds a concise one-line summary of the snapshot including key percentages.
     *
     * @return formatted string describing the statistics
     */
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
