package DiseaseSimulation;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * JavaFX entry point and top-level UI layout for the Disease Simulator.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Constructs the main window with controls, a drawing canvas, charts, and logs</li>
 *   <li>Wires UI components to the SimulationController</li>
 *   <li>Handles resize throttling to avoid excessive redraws</li>
 *   <li>Forwards lifecycle events such as window close to the controller for cleanup</li>
 * </ul>
 * Layout:
 * <ul>
 *   <li>Top: toolbar with load, run, pause, stop, rerun, export, and speed controls</li>
 *   <li>Center: resizable canvas used for rendering the simulation</li>
 *   <li>Right: time-series chart, statistics panel, and event log</li>
 *   <li>All content is wrapped in a ScrollPane for flexible window sizes</li>
 * </ul>
 */
public class MainApp extends Application {

    /**
     * Builds the primary stage, assembles the UI, connects it to the controller,
     * and initiates the first draw. Also registers a throttled resize listener
     * to keep rendering responsive without overloading the UI thread.
     *
     * @param primaryStage the main JavaFX window
     */
    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("Disease Simulator ");

        SimulationController controller = new SimulationController();

        // Top Controls
        Button loadButton = new Button("Load Config");
        Button runButton = new Button("Run");
        Button pauseButton = new Button("Pause");
        Button stopButton = new Button("Stop");
        Button rerunButton = new Button("Rerun");
        Button exportButton = new Button("Export Data");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label speedLabel = new Label("Speed: 1.0x");
        Slider speedSlider = new Slider(0.1, 5.0, 1.0);
        speedSlider.setPrefWidth(150);
        HBox topControls = new HBox(10, loadButton, runButton, pauseButton, stopButton, rerunButton, exportButton, spacer, speedLabel, speedSlider);
        topControls.setPadding(new Insets(10));
        topControls.setAlignment(Pos.CENTER_LEFT);
        topControls.setStyle("-fx-background-color: #f4f4f4; -fx-border-color: lightgrey; -fx-border-width: 0 0 1 0;");
        topControls.setMinHeight(40); // Give the top bar a minimum height

        // Center Canvas
        Canvas simulationCanvas = new Canvas();
        StackPane centerPane = new StackPane(simulationCanvas);
        centerPane.setPadding(new Insets(10));
        centerPane.setStyle("-fx-background-color: white;");
        centerPane.setMinWidth(300);
        centerPane.setMinHeight(300); // Give the canvas a minimum drawable area

        simulationCanvas.widthProperty().bind(centerPane.widthProperty().subtract(centerPane.getPadding().getLeft() + centerPane.getPadding().getRight()));
        simulationCanvas.heightProperty().bind(centerPane.heightProperty().subtract(centerPane.getPadding().getTop() + centerPane.getPadding().getBottom()));

        // Right Panel
        NumberAxis xAxis = new NumberAxis();
        xAxis.setLabel("Time (s)");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Agent Count");
        LineChart<Number, Number> populationChart = new LineChart<>(xAxis, yAxis);
        populationChart.setTitle("Population States Over Time");
        populationChart.setMinHeight(200); // Prevent chart from becoming unusable

        Label statsLabel = new Label("Statistics:");
        statsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        TextArea statsTextArea = new TextArea();
        statsTextArea.setEditable(false);
        statsTextArea.setPrefHeight(220);
        statsTextArea.setMinHeight(150); // Prevent stats from disappearing
        statsTextArea.setStyle("-fx-font-family: 'monospaced';");

        Label logLabel = new Label("Event Log:");
        logLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        TextArea logTextArea = new TextArea();
        logTextArea.setEditable(false);
        logTextArea.setWrapText(true);
        logTextArea.setMinHeight(150); // Prevent log from disappearing

        VBox.setVgrow(populationChart, Priority.ALWAYS);
        VBox.setVgrow(logTextArea, Priority.ALWAYS);
        VBox.setVgrow(statsTextArea, Priority.NEVER);

        VBox rightPanel = new VBox(10, populationChart, statsLabel, statsTextArea, logLabel, logTextArea);
        rightPanel.setPadding(new Insets(10));
        rightPanel.setMinWidth(350);
        rightPanel.setPrefWidth(400);

        //  Assemble the BorderPane
        BorderPane contentPane = new BorderPane();
        contentPane.setTop(topControls);
        contentPane.setCenter(centerPane);
        contentPane.setRight(rightPanel);

        //  Wrap the entire layout in a master ScrollPane
        ScrollPane masterScrollPane = new ScrollPane(contentPane);
        masterScrollPane.setFitToWidth(true);
        masterScrollPane.setFitToHeight(true); // This is key for vertical fluidity

        //  Link UI to Controller ---
        controller.setUIComponents(primaryStage, simulationCanvas, loadButton, runButton, stopButton, pauseButton, rerunButton, exportButton, speedSlider, speedLabel, logTextArea, statsTextArea, populationChart);

        // Throttled Redraw Listener
        PauseTransition resizePause = new PauseTransition(Duration.millis(100));
        ChangeListener<Number> resizeListener = (obs, oldVal, newVal) -> {
            resizePause.setOnFinished(e -> controller.draw());
            resizePause.playFromStart();
        };
        simulationCanvas.widthProperty().addListener(resizeListener);
        simulationCanvas.heightProperty().addListener(resizeListener);

        //  Finalize Scene with the ScrollPane as the root
        Scene scene = new Scene(masterScrollPane, 1200, 750); // Start at a good size
        primaryStage.setScene(scene);
        primaryStage.show();

        // Initial render after layout is realized
        Platform.runLater(() -> controller.draw());

        // Ensure a clean shutdown of simulation resources
        primaryStage.setOnCloseRequest(event -> controller.shutdown());
    }

    /**
     * Launcher for the JavaFX application.
     *
     * @param args command-line arguments passed to JavaFX
     */
    public static void main(String[] args) {
        launch(args);
    }
}
