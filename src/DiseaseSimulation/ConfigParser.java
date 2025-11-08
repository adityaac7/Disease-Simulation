// File: ConfigParser.java
import java.io.File;
import java.io.IOException;
import java.util.Scanner;

/**
 * A utility class to parse a configuration file and populate a Configuration object.
 */
public class ConfigParser {
    public static Configuration parse(File file) throws IOException {
        Configuration config = new Configuration();
        System.out.println("Parsing configuration from: " + file.getAbsolutePath());
        try (Scanner scanner = new Scanner(file)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] parts = line.split("\\s+");
                if (parts.length < 2) {
                    System.out.println("WARNING: Ignoring malformed line: " + line);
                    continue;
                }
                String option = parts[0].toLowerCase();
                try {
                    switch (option) {
                        case "dimensions":
                            config.width = Integer.parseInt(parts[1]);
                            config.height = Integer.parseInt(parts[2]);
                            break;
                        case "exposuredistance":
                            config.exposureDistance = Integer.parseInt(parts[1]);
                            break;
                        case "incubation":
                            config.incubationPeriod = Integer.parseInt(parts[1]);
                            break;
                        case "sickness":
                            config.sicknessTime = Integer.parseInt(parts[1]);
                            break;
                        case "recover":
                            config.recoveryProbability = Double.parseDouble(parts[1]);
                            break;
                        case "random":
                            config.placementStrategy = Configuration.PlacementStrategy.RANDOM;
                            config.agentCount = Integer.parseInt(parts[1]);
                            break;
                        case "grid":
                            config.placementStrategy = Configuration.PlacementStrategy.GRID;
                            config.gridRows = Integer.parseInt(parts[1]);
                            config.gridCols = Integer.parseInt(parts[2]);
                            config.agentCount = config.gridRows * config.gridCols;
                            break;
                        case "squaregrid":
                            config.placementStrategy = Configuration.PlacementStrategy.SQUAREGRID;
                            config.agentCount = Integer.parseInt(parts[1]);
                            break;
                        case "randomgrid":
                            config.placementStrategy = Configuration.PlacementStrategy.RANDOMGRID;
                            config.gridRows = Integer.parseInt(parts[1]);
                            config.gridCols = Integer.parseInt(parts[2]);
                            config.agentCount = Integer.parseInt(parts[3]);
                            break;
                        case "initialsick":
                            config.initialSick = Integer.parseInt(parts[1]);
                            break;
                        case "initialimmune":
                            config.initialImmune = Integer.parseInt(parts[1]);
                            break;
                        case "move":
                            config.movementEnabled = true;
                            config.moveDistance = Integer.parseInt(parts[1]);
                            config.moveDelay = Integer.parseInt(parts[2]);
                            break;
                        default:
                            System.out.println("WARNING: Ignoring unsupported option: " + parts[0]);
                            break;
                    }
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.out.println("WARNING: Ignoring line with invalid format: " + line);
                }
            }
        }
        System.out.println("Parsing complete.");
        System.out.println(config);
        return config;
    }
}
