package DiseaseSimulation;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.*;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class SimulationController {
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

    /**
     * Initializes the controller by linking all JavaFX UI components and setting up event handlers.
     * This method is called once by MainApp.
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
        speedSlider.valueProperty().addListener((obs, o, n)
                -> onSpeedChanged(n.doubleValue()));

        // Initial state of buttons
        runButton.setDisable(true);
        stopButton.setDisable(true);
        pauseButton.setDisable(true);
        rerunButton.setDisable(true);
        exportButton.setDisable(true);
    }
    private void onCanvasClick(MouseEvent event) {
        if (simulationEngine == null) return;
        Agent closestAgent = null;
        double minDistance = Double.MAX_VALUE;
        for (Agent agent : simulationEngine.getAgents()) {
            double dist = Math.hypot(agent.getX() - event.getX(), agent.getY() - event.getY());
            if (dist < minDistance && dist < 10) {
                minDistance = dist;
                closestAgent = agent;
            }
        }
        if (closestAgent != null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Agent Details");
            alert.setHeaderText("Agent #" + closestAgent.getId());
            alert.setContentText(closestAgent.getDetailedInfo());
            alert.showAndWait();
        }
    }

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
                runButton.setDisable(false);
                logTextArea.clear();
                statsTextArea.clear();
                clearChart();
                exportData = new StringBuilder("Time,Vulnerable,Exposed,Sick,Immune,Dead\n");
                logMessage("Configuration loaded. Ready to run.");
                draw();
            } catch (IOException e) {
                logMessage("Error: " + e.getMessage());
            }
        }
    }
    private void onRunButtonPress() {
        simulationEngine.start();
        animationTimer.start();
        startTime = System.currentTimeMillis();
        runButton.setDisable(true);
        loadButton.setDisable(true);
        stopButton.setDisable(false);
        pauseButton.setDisable(false);
        pauseButton.setText("Pause");
        rerunButton.setDisable(true);
        exportButton.setDisable(true);
    }

    private void onStopButtonPress() {
        if (simulationEngine != null) simulationEngine.stop();
        animationTimer.stop();
        stopButton.setDisable(true);
        pauseButton.setDisable(true);
        loadButton.setDisable(false);
        rerunButton.setDisable(false);
        exportButton.setDisable(false);
        updateStatisticsPanel();
    }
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

    private void onRerunButtonPress() {
        logTextArea.clear();
        statsTextArea.clear();
        clearChart();
        simulationEngine.initialize();
        onRunButtonPress();
    }

    private void onExportButtonPress() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Save Simulation Data");
        fc.setInitialFileName("simulation_data.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = fc.showSaveDialog(mainStage);
        if (file != null) {
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                writer.print(exportData.toString());
                logMessage("Data exported to " + file.getName());
                Alert alert = new Alert(Alert.AlertType.INFORMATION,
                        "Simulation data exported to:\n" + file.getAbsolutePath());
                alert.setTitle("Export Successful");
                alert.setHeaderText(null);
                alert.showAndWait();
            } catch (IOException e) {
                logMessage("Error exporting data: " + e.getMessage());
            }
        }
    }

    private void updateStatisticsPanel() {
        if (simulationEngine == null) return;
        SimulationStatistics stats = simulationEngine.getStatistics();
        double elapsedTime = (startTime > 0) ? (System.currentTimeMillis() - startTime) / 1000.0 : 0;
        Map<State, Long> counts = simulationEngine.getAgents().stream().collect(Collectors.
                groupingBy(Agent::getCurrentState, Collectors.counting()));
        Arrays.stream(State.values()).forEach(state -> counts.putIfAbsent(state, 0L));

        String statsText = String.format(
                "Elapsed Time: %.1f s\n\n" +
                        "--- Current Population ---\n" +
                        "Vulnerable: %d\nExposed: %d\nSick: %d\nImmune: %d\nDead: %d\n\n" +
                        "--- Overall Statistics ---\n" +
                        "Total Infections: %d (%.1f%%)\n" +
                        "Peak Sick Count: %d (at %.1fs)\n" +
                        "Case Fatality Rate: %.2f%%",
                elapsedTime,
                counts.get(State.VULNERABLE), counts.get(State.EXPOSED), counts.get(State.SICK),
                counts.get(State.IMMUNE), counts.get(State.DEAD),
                stats.totalInfections, stats.getInfectionRate(),
                stats.peakSickCount, stats.peakSickTime,
                stats.getFatalityRate()
        );
        Platform.runLater(() -> statsTextArea.setText(statsText));
    }

    private final AnimationTimer animationTimer = new AnimationTimer() {
        private long lastChartUpdateTime = 0, lastStatsUpdateTime = 0;
        @Override
        public void handle(long now) {
            draw();
            if (now - lastChartUpdateTime >= 250_000_000) { // 4 Hz
                updateChart();
                lastChartUpdateTime = now;
            }
            if (now - lastStatsUpdateTime >= 500_000_000) { // 2 Hz
                updateStatisticsPanel();
                lastStatsUpdateTime = now;
            }
        }
    };

    private void onSpeedChanged(double value) {
        if (simulationEngine != null) simulationEngine.setSpeedMultiplier(value);
        speedLabel.setText(String.format("Speed: %.1fx", value));
    }

    private void logMessage(String message) {
        Platform.runLater(() -> logTextArea.appendText(message + "\n"));
    }
    public void draw() {
        if (simulationEngine == null || gc == null) return;

        gc.clearRect(0, 0, simulationCanvas.getWidth(), simulationCanvas.getHeight());

        // Define the size for the icons on the canvas
        double iconSize = 16.0;

        for (Agent agent : simulationEngine.getAgents()) {
            // If icons were loaded successfully, draw the image
            if (iconsLoadedSuccessfully) {
                Image icon = agentIcons.get(agent.getCurrentState());
                // Calculate scaling factors
                double scaleX = simulationCanvas.getWidth() / config.width;
                double scaleY = simulationCanvas.getHeight() / config.height;

                // Calculate scaled position
                double drawX = agent.getX() * scaleX;
                double drawY = agent.getY() * scaleY;

                // Draw the image centered on the scaled (x, y) coordinates
                gc.drawImage(icon, drawX - iconSize / 2, drawY - iconSize / 2, iconSize, iconSize);
            }
            // --- Fallback: If icons failed to load, draw the old colored circles ---
            else {
                // Calculate scaling factors
                double scaleX = simulationCanvas.getWidth() / config.width;
                double scaleY = simulationCanvas.getHeight() / config.height;

                // Calculate scaled position
                double drawX = agent.getX() * scaleX;
                double drawY = agent.getY() * scaleY;

                gc.setFill(agent.getCurrentState().color);
                gc.fillOval(drawX - 4, drawY - 4, 8, 8);
            }
        }
    }
    /**
     * Loads the agent icon images from the resources folder into a map for fast access.
     */
    private void loadAgentIcons() {
        agentIcons = new EnumMap<>(State.class); // Use EnumMap for performance with enum keys
        try {
            // The path starts with a "/" which means "from the root of the classpath".
            agentIcons.put(State.VULNERABLE, new Image(Objects.requireNonNull(getClass().
                    getResourceAsStream("/vulnerable.png"))));
            agentIcons.put(State.EXPOSED,    new Image(Objects.requireNonNull(getClass().
                    getResourceAsStream("/exposed.png"))));
            agentIcons.put(State.SICK,       new Image(Objects.requireNonNull(getClass().
                    getResourceAsStream("/sick.png"))));
            agentIcons.put(State.IMMUNE,     new Image(Objects.requireNonNull(getClass().
                    getResourceAsStream("/immune.png"))));
            agentIcons.put(State.DEAD,       new Image(Objects.requireNonNull(getClass().
                    getResourceAsStream("/dead.png"))));

            // Check if any image failed to load (returns null)
            if (agentIcons.containsValue(null)) {
                throw new NullPointerException("One or more icon files could not be found in resources/icons/");
            }

            iconsLoadedSuccessfully = true;
            logMessage("Agent icons loaded successfully.");

        } catch (Exception e) {
            logMessage("ERROR: Could not load agent icons. Check resource paths. Reverting to colored circles.");
            // Print the error to the console for debugging
            e.printStackTrace();
            iconsLoadedSuccessfully = false;
        }
    }


    private void setupChart() {
        vulnerableSeries = new XYChart.Series<>(); vulnerableSeries.setName("Vulnerable");
        exposedSeries = new XYChart.Series<>(); exposedSeries.setName("Exposed");
        sickSeries = new XYChart.Series<>(); sickSeries.setName("Sick");
        immuneSeries = new XYChart.Series<>(); immuneSeries.setName("Immune");
        deadSeries = new XYChart.Series<>(); deadSeries.setName("Dead");
        populationChart.setAnimated(false);
        populationChart.getData().addAll(vulnerableSeries, exposedSeries, sickSeries, immuneSeries, deadSeries);
    }


    private void clearChart() {
        vulnerableSeries.getData().clear();
        exposedSeries.getData().clear();
        sickSeries.getData().clear();
        immuneSeries.getData().clear();
        deadSeries.getData().clear();
    }

    private void updateChart() {
        if (simulationEngine == null) return;
        Map<State, Long> counts = simulationEngine.getAgents().stream().collect(Collectors.
                groupingBy(Agent::getCurrentState, Collectors.counting()));
        Arrays.stream(State.values()).forEach(state -> counts.putIfAbsent(state, 0L));
        double elapsedTime = (System.currentTimeMillis() - startTime) / 1000.0;

        Platform.runLater(() -> {
            vulnerableSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.VULNERABLE)));
            exposedSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.EXPOSED)));
            sickSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.SICK)));
            immuneSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.IMMUNE)));
            deadSeries.getData().add(new XYChart.Data<>(elapsedTime, counts.get(State.DEAD)));
        });
        exportData.append(String.format("%.2f,%d,%d,%d,%d,%d\n", elapsedTime, counts.get(State.VULNERABLE),
                counts.get(State.EXPOSED), counts.get(State.SICK), counts.get(State.IMMUNE), counts.get(State.DEAD)));
    }

public void shutdown() {
        if (simulationEngine != null) simulationEngine.stop();
    }
}

