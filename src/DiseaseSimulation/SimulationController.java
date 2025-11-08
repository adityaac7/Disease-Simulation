package DiseaseSimulation;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Map;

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
    public void setUIComponents(Stage stage, Canvas canvas, Button load, Button run, Button stop, Button pause, Button rerun, Button export, Slider speed, Label speedLbl, TextArea log, TextArea stats, LineChart<Number, Number> chart) {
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
        runButton.setDisable(true);
        stopButton.setDisable(true);
        pauseButton.setDisable(true);
        rerunButton.setDisable(true);
        exportButton.setDisable(true);
    }
}

