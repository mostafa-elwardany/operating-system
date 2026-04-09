package gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.OutputStream;
import java.io.PrintStream;

public class ControlPanel extends VBox {
    private TextArea logArea;
    private Button stepBtn;
    private Button runBtn;
    private Button pauseBtn;
    private ComboBox<String> algorithmCombo;
    private Spinner<Integer> rrQuantumSpinner;
    private Button rrQuantumSetBtn;
    private Label clockLabel;
    private Label statusLabel;

    private Runnable onStep;
    private Runnable onRun;
    private Runnable onPause;
    private java.util.function.Consumer<String> onAlgorithmChange;
    private java.util.function.IntConsumer onQuantumChange;

    public ControlPanel() {
        buildUI();
        redirectSysout();
    }

    private void buildUI() {
        setSpacing(8);
        setPadding(new Insets(10));

        Label title = new Label("Simulation Controls");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));

        // Clock display
        clockLabel = new Label("Clock: 0");
        clockLabel.setFont(Font.font("Monospace", FontWeight.BOLD, 16));
        clockLabel.setTextFill(Color.DARKBLUE);

        // Status
        statusLabel = new Label("Status: Idle");
        statusLabel.setFont(Font.font("System", 12));

        // Algorithm selector
        Label algoLabel = new Label("Scheduling Algorithm:");
        algorithmCombo = new ComboBox<>();
        algorithmCombo.getItems().addAll("Round Robin", "HRRN", "MLFQ");
        algorithmCombo.setValue("Round Robin");
        algorithmCombo.setOnAction(e -> {
            updateQuantumControlsEnabled();
            if (onAlgorithmChange != null) onAlgorithmChange.accept(algorithmCombo.getValue());
        });

        HBox algoBox = new HBox(8, algoLabel, algorithmCombo);
        algoBox.setPadding(new Insets(4, 0, 4, 0));

        // RR Quantum control (runtime)
        Label quantumLabel = new Label("RR Quantum:");
        rrQuantumSpinner = new Spinner<>(1, 50, 2, 1);
        rrQuantumSpinner.setEditable(true);
        rrQuantumSpinner.setPrefWidth(90);
        rrQuantumSetBtn = new Button("Set");
        rrQuantumSetBtn.setOnAction(e -> {
            if (onQuantumChange != null) {
                Integer v = rrQuantumSpinner.getValue();
                if (v != null && v >= 1) onQuantumChange.accept(v);
            }
        });

        HBox quantumBox = new HBox(8, quantumLabel, rrQuantumSpinner, rrQuantumSetBtn);
        quantumBox.setPadding(new Insets(0, 0, 4, 0));

        // Buttons
        stepBtn  = new Button("Step (1 tick)");
        runBtn   = new Button("Run");
        pauseBtn = new Button("Pause");

        styleButton(stepBtn,  "#4a90d9", "#fff");
        styleButton(runBtn,   "#27ae60", "#fff");
        styleButton(pauseBtn, "#e67e22", "#fff");

        stepBtn.setOnAction(e  -> { if (onStep != null)  onStep.run(); });
        runBtn.setOnAction(e   -> { if (onRun != null)   onRun.run(); });
        pauseBtn.setOnAction(e -> { if (onPause != null) onPause.run(); });

        HBox btnBox = new HBox(8, stepBtn, runBtn, pauseBtn);

        // Output log
        Label logTitle = new Label("Output Log:");
        logTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        logArea = new TextArea();
        logArea.setFont(Font.font("Monospace", 11));
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setPrefHeight(300);

        Button clearBtn = new Button("Clear Log");
        clearBtn.setOnAction(e -> logArea.clear());

        getChildren().addAll(title, clockLabel, statusLabel, algoBox, quantumBox, btnBox, logTitle, logArea, clearBtn);

        updateQuantumControlsEnabled();
    }

    private void updateQuantumControlsEnabled() {
        boolean isRR = "Round Robin".equals(algorithmCombo.getValue());
        if (rrQuantumSpinner != null) rrQuantumSpinner.setDisable(!isRR);
        if (rrQuantumSetBtn != null) rrQuantumSetBtn.setDisable(!isRR);
    }

    private void styleButton(Button btn, String bg, String fg) {
        btn.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg +
                     "; -fx-font-weight: bold; -fx-border-radius: 5; -fx-background-radius: 5;");
        btn.setPrefWidth(110);
    }

    // Redirect System.out to the log area
    private void redirectSysout() {
        final PrintStream originalOut = System.out;
        final PrintStream originalErr = System.err;

        OutputStream out = new OutputStream() {
            private StringBuilder buffer = new StringBuilder();

            @Override
            public void write(int b) {
                char c = (char) b;
                buffer.append(c);
                if (c == '\n') {
                    final String line = buffer.toString();
                    buffer.setLength(0);
                    Platform.runLater(() -> {
                        logArea.appendText(line);
                        logArea.setScrollTop(Double.MAX_VALUE);
                    });
                }
            }
        };

        OutputStream teeOut = new OutputStream() {
            @Override
            public void write(int b) {
                try { out.write(b); } catch (Throwable ignored) {}
                try { originalOut.write(b); } catch (Throwable ignored) {}
            }
        };
        OutputStream teeErr = new OutputStream() {
            @Override
            public void write(int b) {
                try { out.write(b); } catch (Throwable ignored) {}
                try { originalErr.write(b); } catch (Throwable ignored) {}
            }
        };

        System.setOut(new PrintStream(teeOut, true));
        System.setErr(new PrintStream(teeErr, true));
    }

    public void setOnStep(Runnable r)  { this.onStep = r; }
    public void setOnRun(Runnable r)   { this.onRun = r; }
    public void setOnPause(Runnable r) { this.onPause = r; }
    public void setOnAlgorithmChange(java.util.function.Consumer<String> c) { this.onAlgorithmChange = c; }

    public void setOnQuantumChange(java.util.function.IntConsumer c) { this.onQuantumChange = c; }

    public void setRRQuantumValue(int q) {
        if (rrQuantumSpinner == null) return;
        int v = Math.max(1, Math.min(50, q));
        rrQuantumSpinner.getValueFactory().setValue(v);
    }

    public void updateClock(int t) {
        Platform.runLater(() -> clockLabel.setText("Clock: " + t));
    }

    public void setStatus(String s) {
        Platform.runLater(() -> statusLabel.setText("Status: " + s));
    }

    public String getSelectedAlgorithm() { return algorithmCombo.getValue(); }
}
