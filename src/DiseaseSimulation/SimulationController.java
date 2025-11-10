package DiseaseSimulation;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Orchestrates user interface behavior and coordinates with the SimulationEngine.
 * Responsibilities include:
 * <ul>
 *   <li>Loading and validating configuration files</li>
 *   <li>Starting, pausing, stopping, and re-running simulations</li>
 *   <li>Rendering agents to the canvas and updating charts</li>
 *   <li>Exporting time series data to CSV</li>
 *   <li>Managing UI state and throttling updates to avoid excessive load</li>
 * </ul>
 * This controller is UI-thread aware and uses Platform.runLater when updating controls.
 */
public class SimulationController {
    /** Maximum time-series points retained per line series to bound memory usage. */
    private static final int MAX_CHART_DATA_POINTS = 1000;

    private Stage mainStage;
    private Canvas simulationCanvas;
    private Button loadButton, runButton, stopButton, pauseButton, rerunButton, exportButton;
    private Slider speedSlider;
    private Label speedLabel;
    private TextArea logTextArea, statsTextArea;
    private LineChart<Number, Number> populationChart;

    private Configuration config;
    private SimulationEngine simulationEngine;
    private GraphicsContext gc;

    private XYChart.Series<Number, Number> vulnerableSeries, exposedSeries, sickSeries, immuneSeries, deadSeries;
    private long startTime;
    private StringBuilder exportData;
    private Map<State, Image> agentIcons;
    private boolean iconsLoadedSuccessfully = false;

    // For proper resource cleanup
    private ChangeListener<Number> canvasResizeListener;

    /**
     * Connects all UI components to the controller and registers event handlers.
     * Initializes drawing context, chart styling, and default button states.
     *
     * @param stage main application stage
     * @param canvas drawing surface for the simulation
     * @param load load-config button
     * @param run run button
     * @param stop stop button
     * @param pause pause/resume button
     * @param rerun rerun button
     * @param export export data button
     * @param speed speed control slider
     * @param speedLbl label that displays the current speed multiplier
     * @param log text area for event logs
     * @param stats text area for statistics
     * @param chart line chart for population time series
     */
    public void setUIComponents(Stage stage, Canvas canvas, Button load, Button run, Button stop, Button pause,
                                Button rerun, Button export, Slider speed, Label speedLbl, TextArea log,
                                TextArea stats, LineChart<Number, Number> chart) {
        this.mainStage = stage;
        this.simulationCanvas = canvas;
        this.loadButton = load;
        this.runButton = run;
        this.stopButton = stop;
        this.pauseButton = pause;
        this.rerunButton = rerun;
        this.exportButton = export;
        this.speedSlider = speed;
        this.speedLabel = speedLbl;
        this.logTextArea = log;
        this.statsTextArea = stats;
        this.populationChart = chart;

        this.gc = simulationCanvas.getGraphicsContext2D();
        loadAgentIcons();
        setupChart();

        // Set up event handlers
        simulationCanvas.setOnMouseClicked(this::onCanvasClick);
        loadButton.setOnAction(e -> onLoadButtonPress());
        runButton.setOnAction(e -> onRunButtonPress());
        stopButton.setOnAction(e -> onStopButtonPress());
        pauseButton.setOnAction(e -> onPauseButtonPress());
        rerunButton.setOnAction(e -> onRerunButtonPress());
        exportButton.setOnAction(e -> onExportButtonPress());
        speedSlider.valueProperty().addListener((obs, o, n) -> onSpeedChanged(n.doubleValue()));

        // Initial state of buttons
        updateButtonStates(false, false);
    }

    /**
     * Enables or disables UI controls based on whether a simulation is loaded and/or running.
     *
     * @param simulationLoaded true if a configuration has been loaded
     * @param simulationRunning true if the engine is currently running
     */
    private void updateButtonStates(boolean simulationLoaded, boolean simulationRunning) {
        loadButton.setDisable(simulationRunning);
        runButton.setDisable(!simulationLoaded || simulationRunning);
        stopButton.setDisable(!simulationRunning);
        pauseButton.setDisable(!simulationRunning);
        rerunButton.setDisable(!simulationLoaded || simulationRunning);
        exportButton.setDisable(simulationLoaded || simulationRunning); // Can export when loaded but not running
    }

    /**
     * Handles canvas clicks by locating the nearest agent under the pointer
     * and showing a detail dialog if an agent is within a small radius.
     *
     * @param event mouse click event on the canvas
     */
    private void onCanvasClick(MouseEvent event) {
        if (simulationEngine == null) return;

        Agent closestAgent = null;
        double minDistance = Double.MAX_VALUE;

        // Use a copy of the agent list for thread safety during iteration
        List<Agent> agents = simulationEngine.getAgents();
        for (Agent agent : agents) {
            // Scale mouse coordinates to simulation coordinates
            double scaleX = simulationCanvas.getWidth() / config.width;
            double scaleY = simulationCanvas.getHeight() / config.height;
            double mouseSimX = event.getX() / scaleX;
            double mouseSimY = event.getY() / scaleY;

            double dist = Math.hypot(agent.getX() - mouseSimX, agent.getY() - mouseSimY);
            if (dist < minDistance && dist < (10 / scaleX)) { // Adjust click radius based on scale
                minDistance = dist;
                closestAgent = agent;
            }
        }

        if (closestAgent != null) {
            showAgentDetails(closestAgent);
        }
    }

    /**
     * Pops up an informational dialog with detailed data for a single agent.
     *
     * @param agent the agent to describe
     */
    private void showAgentDetails(Agent agent) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Agent Details");
        alert.setHeaderText("Agent #" + agent.getId());
        alert.setContentText(agent.getDetailedInfo());
        alert.showAndWait();
    }

    /**
     * Opens a file chooser, parses the selected configuration, initializes the engine,
     * clears prior UI state, and prepares the system to run.
     */
    private void onLoadButtonPress() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Open Configuration File");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files", "*.txt"));
        File file = fc.showOpenDialog(mainStage);

        if (file != null) {
            try {
                config = ConfigParser.parse(file);
                simulationEngine = new SimulationEngine(config, this::logMessage);
                simulationEngine.initialize();

                // Clear UI
                logTextArea.clear();
                statsTextArea.clear();
                clearChart();
                exportData = new StringBuilder("Time,Vulnerable,Exposed,Sick,Immune,Dead\n");

                logMessage("Configuration loaded successfully. Ready to run.");
                updateButtonStates(true, false);
                draw(); // Draw initial state

            } catch (IOException e) {
                showError("File Error", "Failed to load configuration file", e.getMessage());
                logMessage("Error loading file: " + e.getMessage());
            } catch (IllegalArgumentException e) {
                showError("Configuration Error", "Invalid configuration", e.getMessage());
                logMessage("Error: " + e.getMessage());
            }
        }
    }

    /**
     * Starts the simulation engine, begins animation updates, and updates UI state.
     */
    private void onRunButtonPress() {
        if (simulationEngine == null) return;

        try {
            simulationEngine.start();
            animationTimer.start();
            startTime = System.currentTimeMillis();

            pauseButton.setText("Pause");
            updateButtonStates(true, true);

            logMessage("Simulation started.");
        } catch (Exception e) {
            showError("Start Error", "Failed to start simulation", e.getMessage());
            logMessage("Error starting simulation: " + e.getMessage());
        }
    }

    /**
     * Stops the simulation and updates statistics one last time.
     */
    private void onStopButtonPress() {
        if (simulationEngine != null) {
            simulationEngine.stop();
        }
        animationTimer.stop();
        updateButtonStates(true, false);
        updateStatisticsPanel();
        logMessage("Simulation stopped by user.");
    }

    /**
     * Toggles simulation pause/resume and starts or stops the animation timer accordingly.
     */
    private void onPauseButtonPress() {
        if (simulationEngine == null) return;

        if (simulationEngine.isPaused()) {
            simulationEngine.resume();
            pauseButton.setText("Pause");
            animationTimer.start();
        } else {
            simulationEngine.pause();
            pauseButton.setText("Resume");
            animationTimer.stop();
        }
    }

    /**
     * Reinitializes the simulation with the same configuration, clears UI series and logs,
     * and starts a fresh run.
     */
    private void onRerunButtonPress() {
        animationTimer.stop();
        logTextArea.clear();
        statsTextArea.clear();
        clearChart();
        exportData = new StringBuilder("Time,Vulnerable,Exposed,Sick,Immune,Dead\n");

        if (simulationEngine != null) {
            simulationEngine.initialize();
            Platform.runLater(() -> {
                draw();
                onRunButtonPress();  // Start fresh
            });
        }
    }

    /**
     * Exports the accumulated time-series data to a CSV file selected by the user.
     * Shows a success or error dialog based on the outcome.
     */
    private void onExportButtonPress() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Simulation Data");
        fc.setInitialFileName("simulation_data.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fc.showSaveDialog(mainStage);

        if (file != null) {
            try (PrintWriter writer = new PrintWriter(
                    new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
                writer.print(exportData.toString());
                logMessage("Data exported to " + file.getName());

                Alert alert = new Alert(Alert.AlertType.INFORMATION,
                        "Simulation data exported successfully to:\n" + file.getAbsolutePath());
                alert.setTitle("Export Successful");
                alert.setHeaderText(null);
                alert.showAndWait();
            } catch (IOException e) {
                showError("Export Error", "Failed to export data", e.getMessage());
                logMessage("Error exporting data: " + e.getMessage());
            }
        }
    }

    /**
     * Shows an error dialog on the UI thread with a title, header, and message.
     *
     * @param title dialog title
     * @param header short header text
     * @param content detailed message text
     */
    private void showError(String title, String header, String content) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle(title);
            alert.setHeaderText(header);
            alert.setContentText(content);
            alert.showAndWait();
        });
    }

    /**
     * Computes and displays the latest statistics, including current population counts,
     * infection rates, recovery and fatality rates, and peak sick metrics.
     * This method is throttled by the animation timer.
     */
    private void updateStatisticsPanel() {
        if (simulationEngine == null) return;

        try {
            SimulationStatistics stats = simulationEngine.getStatistics();
            double elapsedTime = (startTime > 0) ? (System.currentTimeMillis() - startTime) / 1000.0 : 0;

            Map<State, Long> counts = simulationEngine.getAgents().stream()
                    .collect(Collectors.groupingBy(Agent::getCurrentState, Collectors.counting()));

            Arrays.stream(State.values()).forEach(state -> counts.putIfAbsent(state, 0L));

            String statsText = String.format(
                    "Elapsed Time: %.1f s\n\n" +
                            "--- Current Population ---\n" +
                            "Vulnerable: %d\nExposed: %d\nSick: %d\nImmune: %d\nDead: %d\n\n" +
                            "--- Overall Statistics ---\n" +
                            "Total Infections: %d (%.1f%%)\n" +
                            "Peak Sick Count: %d (at %.1fs)\n" +
                            "Case Fatality Rate: %.2f%%\n" +
                            "Recovery Rate: %.2f%%",
                    elapsedTime,
                    counts.get(State.VULNERABLE), counts.get(State.EXPOSED), counts.get(State.SICK),
                    counts.get(State.IMMUNE), counts.get(State.DEAD),
                    stats.totalInfections, stats.getInfectionRate(),
                    stats.peakSickCount, stats.peakSickTime,
                    stats.getFatalityRate(),
                    stats.getRecoveryRate()
            );

            Platform.runLater(() -> statsTextArea.setText(statsText));
        } catch (Exception e) {
            logMessage("Error updating statistics: " + e.getMessage());
        }
    }

    /**
     * Animation callback that drives periodic redraws and throttled updates
     * for the time-series chart and statistics panel.
     * Chart updates occur at approximately 4 Hz; stats updates at approximately 2 Hz.
     */
    private final AnimationTimer animationTimer = new AnimationTimer() {
        private long lastChartUpdateTime = 0;
        private long lastStatsUpdateTime = 0;

        @Override
        public void handle(long now) {
            try {
                draw();

                // Update chart at 4 Hz
                if (now - lastChartUpdateTime >= 250_000_000L) {
                    updateChart();
                    lastChartUpdateTime = now;
                }

                // Update stats at 2 Hz
                if (now - lastStatsUpdateTime >= 500_000_000L) {
                    updateStatisticsPanel();
                    lastStatsUpdateTime = now;
                }
            } catch (Exception e) {
                logMessage("Animation error: " + e.getMessage());
                e.printStackTrace();
            }
        }
    };

    /**
     * Responds to changes in the speed slider by updating the simulation speed multiplier
     * and refreshing the label to reflect the new value.
     *
     * @param value new speed multiplier
     */
    private void onSpeedChanged(double value) {
        if (simulationEngine != null) {
            simulationEngine.setSpeedMultiplier(value);
        }
        speedLabel.setText(String.format("Speed: %.1fx", value));
    }

    /**
     * Appends a message to the log panel. To bound memory usage, old content is pruned
     * when the log grows beyond a fixed size.
     *
     * @param message line to append to the log
     */
    private void logMessage(String message) {
        Platform.runLater(() -> {
            if (logTextArea.getLength() > 5000) { // Prevent excessive memory usage
                logTextArea.deleteText(0, 2000);
            }
            logTextArea.appendText(message + "\n");
            logTextArea.setScrollTop(Double.MAX_VALUE);
        });
    }

    /**
     * Renders all agents on the canvas. Uses icons if available; otherwise falls back to
     * colored circles based on agent state. Scales positions to fit the current canvas size.
     * Guards against invalid canvas sizes and logs errors rather than propagating exceptions.
     */
    public void draw() {
        if (simulationEngine == null || gc == null || config == null) return;

        try {
            double canvasWidth = simulationCanvas.getWidth();
            double canvasHeight = simulationCanvas.getHeight();

            if (canvasWidth <= 0 || canvasHeight <= 0) return;

            gc.clearRect(0, 0, canvasWidth, canvasHeight);

            double iconSize = 16.0;
            double scaleX = canvasWidth / config.width;
            double scaleY = canvasHeight / config.height;

            // Use a copy for thread-safe iteration
            List<Agent> agents = simulationEngine.getAgents();
            for (Agent agent : agents) {
                double drawX = agent.getX() * scaleX;
                double drawY = agent.getY() * scaleY;

                if (iconsLoadedSuccessfully) {
                    Image icon = agentIcons.get(agent.getCurrentState());
                    if (icon != null) {
                        gc.drawImage(icon, drawX - iconSize / 2, drawY - iconSize / 2, iconSize, iconSize);
                    }
                } else {
                    // Fallback: colored circles
                    gc.setFill(agent.getCurrentState().color);
                    gc.fillOval(drawX - 4, drawY - 4, 8, 8);
                }
            }
        } catch (Exception e) {
            logMessage("Drawing error: " + e.getMessage());
        }
    }

    /**
     * Attempts to load agent state icons from the classpath. If loading fails,
     * a colored-circle fallback is used for rendering.
     */
    private void loadAgentIcons() {
        agentIcons = new EnumMap<>(State.class);

        try {
            agentIcons.put(State.VULNERABLE, new Image(Objects.requireNonNull(
                    getClass().getResourceAsStream("/vulnerable.png"))));
            agentIcons.put(State.EXPOSED, new Image(Objects.requireNonNull(
                    getClass().getResourceAsStream("/exposed.png"))));
            agentIcons.put(State.SICK, new Image(Objects.requireNonNull(
                    getClass().getResourceAsStream("/sick.png"))));
            agentIcons.put(State.IMMUNE, new Image(Objects.requireNonNull(
                    getClass().getResourceAsStream("/immune.png"))));
            agentIcons.put(State.DEAD, new Image(Objects.requireNonNull(
                    getClass().getResourceAsStream("/dead.png"))));

            iconsLoadedSuccessfully = true;
            logMessage("Agent icons loaded successfully.");

        } catch (Exception e) {
            logMessage("Warning: Could not load agent icons. Using colored circles instead.");
            iconsLoadedSuccessfully = false;
        }
    }

    /**
     * Configures the population chart, creates series for each state,
     * disables node symbols for performance, and applies consistent colors via CSS.
     */
    private void setupChart() {
        vulnerableSeries = new XYChart.Series<>();
        vulnerableSeries.setName("Vulnerable");
        exposedSeries = new XYChart.Series<>();
        exposedSeries.setName("Exposed");
        sickSeries = new XYChart.Series<>();
        sickSeries.setName("Sick");
        immuneSeries = new XYChart.Series<>();
        immuneSeries.setName("Immune");
        deadSeries = new XYChart.Series<>();
        deadSeries.setName("Dead");

        populationChart.setAnimated(false);
        populationChart.setCreateSymbols(false);
        populationChart.getData().clear();
        populationChart.getData().addAll(vulnerableSeries, exposedSeries, sickSeries, immuneSeries, deadSeries);

        // Apply custom colors using a robust CSS approach
        String customCss =
                ".chart-series-line { -fx-stroke-width: 2px; } " +
                        ".default-color0.chart-series-line { -fx-stroke: " + toHexString(State.VULNERABLE.color) + "; } " +
                        ".default-color0.chart-legend-item-symbol { -fx-background-color: " + toHexString(State.VULNERABLE.color) + ", white; } " +
                        ".default-color1.chart-series-line { -fx-stroke: " + toHexString(State.EXPOSED.color) + "; } " +
                        ".default-color1.chart-legend-item-symbol { -fx-background-color: " + toHexString(State.EXPOSED.color) + ", white; } " +
                        ".default-color2.chart-series-line { -fx-stroke: " + toHexString(State.SICK.color) + "; } " +
                        ".default-color2.chart-legend-item-symbol { -fx-background-color: " + toHexString(State.SICK.color) + ", white; } " +
                        ".default-color3.chart-series-line { -fx-stroke: " + toHexString(State.IMMUNE.color) + "; } " +
                        ".default-color3.chart-legend-item-symbol { -fx-background-color: " + toHexString(State.IMMUNE.color) + ", white; } " +
                        ".default-color4.chart-series-line { -fx-stroke: " + toHexString(State.DEAD.color) + "; } " +
                        ".default-color4.chart-legend-item-symbol { -fx-background-color: " + toHexString(State.DEAD.color) + ", white; }";

        populationChart.setStyle(customCss);
    }

    /**
     * Clears all data points from every time-series to prepare for a fresh run.
     */
    private void clearChart() {
        if (vulnerableSeries != null) vulnerableSeries.getData().clear();
        if (exposedSeries != null) exposedSeries.getData().clear();
        if (sickSeries != null) sickSeries.getData().clear();
        if (immuneSeries != null) immuneSeries.getData().clear();
        if (deadSeries != null) deadSeries.getData().clear();
    }

    /**
     * Samples current population counts, appends them to the chart and CSV buffer,
     * and trims old points to keep memory bounded.
     */
    private void updateChart() {
        if (simulationEngine == null) return;

        try {
            Map<State, Long> counts = simulationEngine.getAgents().stream()
                    .collect(Collectors.groupingBy(Agent::getCurrentState, Collectors.counting()));

            Arrays.stream(State.values()).forEach(state -> counts.putIfAbsent(state, 0L));
            double elapsedTime = (System.currentTimeMillis() - startTime) / 1000.0;

            Platform.runLater(() -> {
                // Add new data points
                vulnerableSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.VULNERABLE)));
                exposedSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.EXPOSED)));
                sickSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.SICK)));
                immuneSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.IMMUNE)));
                deadSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.DEAD)));

                // Remove old data points to prevent memory leak
                trimSeriesData(vulnerableSeries);
                trimSeriesData(exposedSeries);
                trimSeriesData(sickSeries);
                trimSeriesData(immuneSeries);
                trimSeriesData(deadSeries);
            });

            // Add to export data
            exportData.append(String.format("%.2f,%d,%d,%d,%d,%d\n",
                    elapsedTime,
                    counts.get(State.VULNERABLE),
                    counts.get(State.EXPOSED),
                    counts.get(State.SICK),
                    counts.get(State.IMMUNE),
                    counts.get(State.DEAD)));

        } catch (Exception e) {
            logMessage("Chart update error: " + e.getMessage());
        }
    }

    /**
     * Removes oldest points from a line series until it fits the memory budget.
     *
     * @param series series to trim
     */
    private void trimSeriesData(XYChart.Series<Number, Number> series) {
        while (series.getData().size() > MAX_CHART_DATA_POINTS) {
            series.getData().remove(0);
        }
    }

    /**
     * Converts a JavaFX Color to a hex string suitable for CSS styling.
     *
     * @param color color to convert
     * @return hex string in the form #RRGGBB
     */
    private String toHexString(Color color) {
        return String.format("#%02X%02X%02X",
                (int) (color.getRed() * 255),
                (int) (color.getGreen() * 255),
                (int) (color.getBlue() * 255));
    }

    /**
     * Stops the simulation engine if running and halts animation updates.
     * Intended to be called during application shutdown.
     */
    public void shutdown() {
        if (simulationEngine != null) {
            simulationEngine.stop();
        }
        animationTimer.stop();
    }
}
