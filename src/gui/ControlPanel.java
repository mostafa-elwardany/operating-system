package gui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class ControlPanel extends VBox {
    private TextArea logArea;
    private Button stepBtn;
    private Button runBtn;
    private Button pauseBtn;
    private ComboBox<String> algorithmCombo;
    private Spinner<Integer> rrQuantumSpinner;
    private Button rrQuantumSetBtn;
    private Spinner<Integer> instructionsPerTickSpinner;
    private Button instructionsPerTickSetBtn;
    private VBox logSection;

    private VBox arrivalsBox;
    private Map<String, Spinner<Integer>> arrivalSpinnersByProgram;
    private Button arrivalSetBtn;
    private Label clockLabel;
    private Label statusLabel;

    
    private VBox inputRow;
    private Label inputPromptLabel;
    private TextField inputField;
    private Button inputSubmitBtn;
    private Label inputErrorLabel;
    private String currentExpectedType;
    private Consumer<String> pendingInputCallback;
    private long activeInputRequestId;

    private Runnable onStep;
    private Runnable onRun;
    private Runnable onPause;
    private java.util.function.Consumer<String> onAlgorithmChange;
    private java.util.function.IntConsumer onQuantumChange;
    private java.util.function.IntConsumer onInstructionsPerTickChange;
    private java.util.function.Consumer<Map<String, Integer>> onArrivalTimesChange;

    public ControlPanel() {
        buildUI();
        redirectSysout();
    }

    private void buildUI() {
        setSpacing(8);
        setPadding(new Insets(10));

        Label title = new Label("Simulation Controls");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));

        
        clockLabel = new Label("Clock: 0");
        clockLabel.setFont(Font.font("Monospace", FontWeight.BOLD, 16));
        clockLabel.setTextFill(Color.DARKBLUE);

        
        statusLabel = new Label("Status: Idle");
        statusLabel.setFont(Font.font("System", 12));

        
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

        
        Label instrPerTickLabel = new Label("Instr / Tick:");
        instructionsPerTickSpinner = new Spinner<>(1, 200, 1, 1);
        instructionsPerTickSpinner.setEditable(true);
        instructionsPerTickSpinner.setPrefWidth(90);
        instructionsPerTickSetBtn = new Button("Set");
        instructionsPerTickSetBtn.setOnAction(e -> {
            if (onInstructionsPerTickChange != null) {
                Integer v = instructionsPerTickSpinner.getValue();
                if (v != null && v >= 1) onInstructionsPerTickChange.accept(v);
            }
        });
        HBox instrPerTickBox = new HBox(8, instrPerTickLabel, instructionsPerTickSpinner, instructionsPerTickSetBtn);
        instrPerTickBox.setPadding(new Insets(0, 0, 4, 0));

        
        Label arrivalsTitle = new Label("Program Arrivals (time):");
        arrivalsTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        arrivalSpinnersByProgram = new LinkedHashMap<>();
        arrivalsBox = new VBox(6);
        arrivalSetBtn = new Button("Set Arrivals");
        arrivalSetBtn.setOnAction(e -> {
            if (onArrivalTimesChange != null)
                onArrivalTimesChange.accept(getArrivalTimesByProgram());
        });

        
        stepBtn  = new Button("Step (1 tick)");
        runBtn   = new Button("Run");
        pauseBtn = new Button("Pause");
        styleButton(stepBtn,  "#4a90d9", "#fff");
        styleButton(runBtn,   "#27ae60", "#fff");
        styleButton(pauseBtn, "#e67e22", "#fff");
        stepBtn.setOnAction(e  -> { if (onStep  != null) onStep.run(); });
        runBtn.setOnAction(e   -> { if (onRun   != null) onRun.run(); });
        pauseBtn.setOnAction(e -> { if (onPause != null) onPause.run(); });
        HBox btnBox = new HBox(8, stepBtn, runBtn, pauseBtn);

        
        inputPromptLabel = new Label("Waiting for input...");
        inputPromptLabel.setFont(Font.font("System", FontWeight.BOLD, 12));
        inputPromptLabel.setTextFill(Color.web("#c0392b"));

        inputField = new TextField();
        inputField.setPromptText("Type value and press Enter or Submit");
        inputField.setPrefWidth(200);

        inputSubmitBtn = new Button("Submit");
        styleButton(inputSubmitBtn, "#c0392b", "#fff");
        inputSubmitBtn.setPrefWidth(80);

        inputErrorLabel = new Label();
        inputErrorLabel.setFont(Font.font("System", FontWeight.BOLD, 11));
        inputErrorLabel.setTextFill(Color.web("#c0392b"));
        inputErrorLabel.setVisible(false);
        inputErrorLabel.setManaged(false);

        Runnable submitAction = () -> {
            String value = inputField.getText().trim();
            if (value.isEmpty()) {
                showInputError("Input cannot be empty. Please enter a value.");
                return;
            }
            if ("integer".equals(currentExpectedType)) {
                try { Integer.parseInt(value); }
                catch (NumberFormatException ex) {
                    showInputError("Expected an integer. Got: \"" + value + "\"");
                    return;
                }
            }
            hideInputError();
            if (pendingInputCallback != null) {
                inputField.clear();
                inputField.setDisable(true);
                inputSubmitBtn.setDisable(true);
                Consumer<String> cb = pendingInputCallback;
                pendingInputCallback = null;
                cb.accept(value);
            }
        };

        inputSubmitBtn.setOnAction(e -> submitAction.run());
        inputField.setOnAction(e -> submitAction.run());

        inputRow = new VBox(4,
                inputPromptLabel,
                new HBox(6, inputField, inputSubmitBtn),
                inputErrorLabel);
        inputRow.setPadding(new Insets(6));
        inputRow.setStyle("-fx-background-color: #fff3cd; -fx-border-color: #e0a800; " +
                          "-fx-border-radius: 5; -fx-background-radius: 5;");
        inputRow.setVisible(false);
        inputRow.setManaged(false);

        
        Label logTitle = new Label("Output Log:");
        logTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        logArea = new TextArea();
        logArea.setFont(Font.font("Monospace", 11));
        logArea.setEditable(false);
        logArea.setWrapText(true);
        logArea.setPrefHeight(300);
        logArea.setMinHeight(120);
        logArea.setMaxHeight(Double.MAX_VALUE);
        Button clearBtn = new Button("Clear Log");
        clearBtn.setOnAction(e -> logArea.clear());
        logSection = new VBox(6, logTitle, logArea, clearBtn);
        logSection.setPadding(new Insets(6, 0, 0, 0));
        VBox.setVgrow(logArea, Priority.ALWAYS);

        getChildren().addAll(
                title,
                clockLabel,
                statusLabel,
                algoBox,
                quantumBox,
                instrPerTickBox,
                arrivalsTitle,
                arrivalsBox,
                arrivalSetBtn,
                btnBox,
                inputRow
        );

        updateQuantumControlsEnabled();
    }

    

    public void showInputPrompt(String prompt, String expectedType, Consumer<String> callback, long requestId) {
        this.activeInputRequestId = requestId;
        this.pendingInputCallback = callback;
        this.currentExpectedType = (expectedType == null) ? "any" : expectedType;
        String typeHint = "integer".equals(currentExpectedType) ? "  [expected: integer]"
                        : "string".equals(currentExpectedType)  ? "  [expected: text]" : "";
        inputPromptLabel.setText("\u2328  " + prompt + typeHint + ":");
        inputField.setPromptText("integer".equals(currentExpectedType)
                ? "Enter a whole number (e.g. 5)"
                : "Type value and press Enter or Submit");
        inputField.clear();
        inputField.setDisable(false);
        inputSubmitBtn.setDisable(false);
        hideInputError();
        inputRow.setVisible(true);
        inputRow.setManaged(true);
        setStatus("Waiting for input...");
        inputField.requestFocus();
        System.out.println("[INPUT REQUIRED] " + prompt + typeHint);
    }

    public void hideInputPrompt(long requestId) {
        if (requestId != activeInputRequestId) return;
        inputRow.setVisible(false);
        inputRow.setManaged(false);
        pendingInputCallback = null;
        currentExpectedType = "any";
        hideInputError();
        setStatus("Running...");
    }

    private void showInputError(String message) {
        inputErrorLabel.setText("\u26A0 " + message);
        inputErrorLabel.setVisible(true);
        inputErrorLabel.setManaged(true);
        inputField.requestFocus();
        inputField.selectAll();
    }

    private void hideInputError() {
        inputErrorLabel.setVisible(false);
        inputErrorLabel.setManaged(false);
        inputErrorLabel.setText("");
    }

    private void updateQuantumControlsEnabled() {
        boolean isRR = "Round Robin".equals(algorithmCombo.getValue());
        if (rrQuantumSpinner != null) rrQuantumSpinner.setDisable(!isRR);
        if (rrQuantumSetBtn  != null) rrQuantumSetBtn.setDisable(!isRR);
    }

    private void styleButton(Button btn, String bg, String fg) {
        btn.setStyle("-fx-background-color: " + bg + "; -fx-text-fill: " + fg
                + "; -fx-font-weight: bold; -fx-border-radius: 5; -fx-background-radius: 5;");
        btn.setPrefWidth(110);
    }

    private void redirectSysout() {
        final PrintStream originalOut = System.out;
        final PrintStream originalErr = System.err;
        final Charset charset = Charset.defaultCharset();

        OutputStream guiStream = new OutputStream() {
            private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            @Override
            public void write(int b) {
                
                if (b == '\r') return;
                buffer.write(b);
                if (b == '\n') flushBuffer();
            }

            @Override
            public void flush() {
                flushBuffer();
            }

            private void flushBuffer() {
                if (buffer.size() == 0) return;
                final String text = new String(buffer.toByteArray(), charset);
                buffer.reset();
                Platform.runLater(() -> {
                    logArea.appendText(text);
                    logArea.setScrollTop(Double.MAX_VALUE);
                });
            }
        };

        OutputStream teeOut = new OutputStream() {
            @Override public void write(int b) {
                try { guiStream.write(b); } catch (Throwable ignored) {}
                try { originalOut.write(b); } catch (Throwable ignored) {}
            }
        };
        OutputStream teeErr = new OutputStream() {
            @Override public void write(int b) {
                try { guiStream.write(b); } catch (Throwable ignored) {}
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
    public void setOnInstructionsPerTickChange(java.util.function.IntConsumer c) { this.onInstructionsPerTickChange = c; }
    public void setOnArrivalTimesChangeByProgram(java.util.function.Consumer<Map<String, Integer>> c) { this.onArrivalTimesChange = c; }

    public void setRRQuantumValue(int q) {
        if (rrQuantumSpinner == null) return;
        rrQuantumSpinner.getValueFactory().setValue(Math.max(1, Math.min(50, q)));
    }

    public void setInstructionsPerTickValue(int n) {
        if (instructionsPerTickSpinner == null) return;
        instructionsPerTickSpinner.getValueFactory().setValue(Math.max(1, Math.min(200, n)));
    }

    public void setPrograms(List<String> programFiles, Map<String, Integer> arrivalTimes) {
        arrivalsBox.getChildren().clear();
        arrivalSpinnersByProgram.clear();
        if (programFiles == null || programFiles.isEmpty()) {
            arrivalsBox.getChildren().add(new Label("(No programs found)"));
            return;
        }
        for (String programPath : programFiles) {
            String displayName = basename(programPath);
            int initial = (arrivalTimes != null && arrivalTimes.containsKey(programPath))
                    ? Math.max(0, arrivalTimes.get(programPath)) : 0;
            Spinner<Integer> spinner = new Spinner<>(0, 500, initial, 1);
            spinner.setEditable(true);
            spinner.setPrefWidth(90);
            arrivalSpinnersByProgram.put(programPath, spinner);
            arrivalsBox.getChildren().add(new HBox(8, new Label(displayName + ":"), spinner));
        }
    }

    public void setArrivalTimesByProgram(Map<String, Integer> arrivalTimes) {
        if (arrivalTimes == null) return;
        for (Map.Entry<String, Spinner<Integer>> e : arrivalSpinnersByProgram.entrySet()) {
            Integer t = arrivalTimes.get(e.getKey());
            if (t != null) e.getValue().getValueFactory().setValue(Math.max(0, t));
        }
    }

    public void updateClock(int t) {
        Platform.runLater(() -> clockLabel.setText("Clock: " + t));
    }

    public void setStatus(String s) {
        Platform.runLater(() -> statusLabel.setText("Status: " + s));
    }

    public String getSelectedAlgorithm() { return algorithmCombo.getValue(); }

    public int getInstructionsPerTickValue() {
        if (instructionsPerTickSpinner == null) return 1;
        Integer v = instructionsPerTickSpinner.getValue();
        return (v == null) ? 1 : Math.max(1, v);
    }

    public Map<String, Integer> getArrivalTimesByProgram() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (Map.Entry<String, Spinner<Integer>> e : arrivalSpinnersByProgram.entrySet()) {
            Integer v = e.getValue().getValue();
            map.put(e.getKey(), (v == null) ? 0 : Math.max(0, v));
        }
        return map;
    }

    private static String basename(String path) {
        if (path == null) return "";
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return (slash >= 0 && slash + 1 < path.length()) ? path.substring(slash + 1) : path;
    }

    public VBox getLogSection() { return logSection; }
}
