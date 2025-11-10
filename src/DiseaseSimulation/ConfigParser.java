package DiseaseSimulation;

import java.io.File;
import java.io.IOException;
import java.util.Scanner;

/**
 * Parses a plain-text configuration file into a Configuration instance.
 * Comments beginning with '#' and blank lines are ignored. Each non-empty line
 * starts with an option name followed by one or more values, separated by
 * whitespace. Unknown options are skipped with a warning. After parsing, the
 * result is validated; invalid settings raise an error with line numbers.
 *
 * Example file:
 * <pre>
 * # World and disease timing
 * dimensions 1200 800
 * exposuredistance 8
 * incubation 30
 * sickness 120
 * recover 0.85
 *
 * # Placement and counts
 * grid 20 25
 * initialsick 10
 * initialimmune 5
 *
 * # Movement
 * move 2 25
 * </pre>
 */
public class ConfigParser {

    /**
     * Reads and parses a configuration file, then validates the result.
     * Lines beginning with '#' and empty lines are ignored.
     * Malformed lines and unknown options are reported with line numbers.
     *
     * @param file configuration file to parse
     * @return a validated Configuration instance
     * @throws IOException if the file cannot be opened or read
     * @throws IllegalArgumentException if a value is invalid or final validation fails
     */
    public static Configuration parse(File file) throws IOException, IllegalArgumentException {
        Configuration config = new Configuration();
        System.out.println("Parsing configuration from: " + file.getAbsolutePath());

        try (Scanner scanner = new Scanner(file)) {
            int lineNumber = 0;

            while (scanner.hasNextLine()) {
                lineNumber++;
                String line = scanner.nextLine().trim();

                // Skip empty lines and comments
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }

                String[] parts = line.split("\\s+");
                if (parts.length < 2) {
                    System.out.println("WARNING: Line " + lineNumber + " - Ignoring malformed line: " + line);
                    continue;
                }

                String option = parts[0].toLowerCase();

                try {
                    switch (option) {
                        case "dimensions":
                            if (parts.length < 3) {
                                throw new IllegalArgumentException(
                                        "dimensions requires 2 values: dimensions <width> <height>");
                            }
                            config.width = parseInt(parts[1], "width");
                            config.height = parseInt(parts[2], "height");
                            break;

                        case "exposuredistance":
                            config.exposureDistance = parseInt(parts[1], "exposureDistance");
                            break;

                        case "incubation":
                            config.incubationPeriod = parseInt(parts[1], "incubation");
                            break;

                        case "sickness":
                            config.sicknessTime = parseInt(parts[1], "sickness");
                            break;

                        case "recover":
                            config.recoveryProbability = parseDouble(parts[1], "recover");
                            break;

                        case "random":
                            config.placementStrategy = Configuration.PlacementStrategy.RANDOM;
                            config.agentCount = parseInt(parts[1], "agent count");
                            break;

                        case "grid":
                            if (parts.length < 3) {
                                throw new IllegalArgumentException(
                                        "grid requires 2 values: grid <rows> <cols>");
                            }
                            config.placementStrategy = Configuration.PlacementStrategy.GRID;
                            config.gridRows = parseInt(parts[1], "grid rows");
                            config.gridCols = parseInt(parts[2], "grid cols");
                            config.agentCount = config.gridRows * config.gridCols;
                            break;

                        case "squaregrid":
                            config.placementStrategy = Configuration.PlacementStrategy.SQUAREGRID;
                            config.agentCount = parseInt(parts[1], "agent count");
                            break;

                        case "randomgrid":
                            if (parts.length < 4) {
                                throw new IllegalArgumentException(
                                        "randomgrid requires 3 values: randomgrid <rows> <cols> <count>");
                            }
                            config.placementStrategy = Configuration.PlacementStrategy.RANDOMGRID;
                            config.gridRows = parseInt(parts[1], "grid rows");
                            config.gridCols = parseInt(parts[2], "grid cols");
                            config.agentCount = parseInt(parts[3], "agent count");
                            break;

                        case "initialsick":
                            config.initialSick = parseInt(parts[1], "initialSick");
                            break;

                        case "initialimmune":
                            config.initialImmune = parseInt(parts[1], "initialImmune");
                            break;

                        case "move":
                            if (parts.length < 3) {
                                throw new IllegalArgumentException(
                                        "move requires 2 values: move <distance> <delay>");
                            }
                            config.movementEnabled = true;
                            config.moveDistance = parseInt(parts[1], "move distance");
                            config.moveDelay = parseInt(parts[2], "move delay");
                            break;

                        default:
                            System.out.println("WARNING: Line " + lineNumber +
                                    " - Ignoring unsupported option: " + parts[0]);
                            break;
                    }
                } catch (NumberFormatException e) {
                    String errorMsg = String.format(
                            "Line %d - Invalid number format for '%s': %s",
                            lineNumber, option, e.getMessage());
                    System.err.println("ERROR: " + errorMsg);
                    throw new IllegalArgumentException(errorMsg, e);
                } catch (IllegalArgumentException e) {
                    String errorMsg = String.format(
                            "Line %d - %s", lineNumber, e.getMessage());
                    System.err.println("ERROR: " + errorMsg);
                    throw new IllegalArgumentException(errorMsg, e);
                }
            }
        }

        // Validate the complete configuration
        try {
            config.validate();
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR: Configuration validation failed: " + e.getMessage());
            throw e;
        }

        System.out.println("Parsing complete and validated successfully.");
        System.out.println(config);
        return config;
    }

    /**
     * Parses an integer with a clear error message for invalid input.
     *
     * @param value raw token to parse
     * @param paramName logical parameter name for diagnostics
     * @return parsed integer value
     * @throws NumberFormatException if the token is not a valid integer
     */
    private static int parseInt(String value, String paramName) throws NumberFormatException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new NumberFormatException(
                    String.format("'%s' is not a valid integer for parameter '%s'", value, paramName));
        }
    }

    /**
     * Parses a double with a clear error message for invalid input.
     *
     * @param value raw token to parse
     * @param paramName logical parameter name for diagnostics
     * @return parsed double value
     * @throws NumberFormatException if the token is not a valid number
     */
    private static double parseDouble(String value, String paramName) throws NumberFormatException {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new NumberFormatException(
                    String.format("'%s' is not a valid number for parameter '%s'", value, paramName));
        }
    }
}
