package gui;

import interpreter.Interpreter;
import interpreter.InputProvider;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import main.Clock;
import memory.DiskManager;
import memory.Memory;
import mutex.MutexManager;
import process.Process;
import process.ProcessManager;
import scheduler.*;

import java.util.Map;

public class MainWindow extends Application {

    private Memory memory;
    private MutexManager mutexManager;
    private Scheduler scheduler;
    private ProcessManager processManager;
    private Interpreter interpreter;
    private Clock clock;

    private MemoryPanel memoryPanel;
    private QueuePanel queuePanel;
    private MutexPanel mutexPanel;
    private ControlPanel controlPanel;

    private Thread runThread;
    private volatile boolean paused = false;
    private final Object simLock = new Object();

    
    private int lastRunningPid = -1;

    @Override
    public void start(Stage primaryStage) {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            System.err.println("[FATAL] Uncaught exception on thread: " + t.getName());
            e.printStackTrace();
        });

        initializeComponents("Round Robin");

        
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #f4f6f9;");

        Label header = new Label("OS Simulation - GUC CSEN 602");
        header.setFont(Font.font("System", FontWeight.BOLD, 18));
        header.setTextFill(Color.web("#1a1a2e"));
        header.setPadding(new Insets(12, 16, 12, 16));
        header.setStyle("-fx-background-color: #d0e8ff; -fx-border-color: #a0c4e8; " +
                "-fx-border-width: 0 0 1 0;");
        header.setMaxWidth(Double.MAX_VALUE);
        root.setTop(header);

        queuePanel   = new QueuePanel(scheduler);
        mutexPanel   = new MutexPanel();
        VBox leftCol = new VBox(12, queuePanel, mutexPanel);
        leftCol.setPadding(new Insets(10));
        leftCol.setMinWidth(380);
        leftCol.setStyle("-fx-background-color: white; -fx-border-color: #dde; " +
                "-fx-border-width: 0 1 0 0;");

        memoryPanel = new MemoryPanel(memory);
        memoryPanel.setStyle("-fx-background-color: white;");

        controlPanel = new ControlPanel();
        controlPanel.setMinWidth(340);
        interpreter.setInputProvider(new GuiInputProvider(controlPanel));
        controlPanel.setStyle("-fx-background-color: #fafafa; -fx-border-color: #dde; " +
                "-fx-border-width: 0 0 0 1;");

        
        controlPanel.setOnStep(() -> {
            if (!clock.hasWork()) {
                controlPanel.setStatus("All processes finished");
                try { mutexManager.resetAll(); } catch (Throwable ignored) {}
                Platform.runLater(this::refreshAll);
                return;
            }
            new Thread(() -> {
                try { synchronized (simLock) { clock.stepOnce(); } }
                catch (Throwable t) {
                    paused = true;
                    controlPanel.setStatus("Error (see log)");
                    t.printStackTrace();
                }
            }, "sim-step").start();
        });

        controlPanel.setOnRun(() -> {
            if (runThread != null && runThread.isAlive()) return;
            paused = false;
            controlPanel.setStatus("Running...");
            runThread = new Thread(() -> {
                while (!paused && clock.hasWork()) {
                    try { synchronized (simLock) { clock.stepOnce(); } }
                    catch (Throwable t) {
                        paused = true;
                        controlPanel.setStatus("Error (see log)");
                        t.printStackTrace();
                        break;
                    }
                    try { Thread.sleep(500); } catch (InterruptedException ignored) {}
                }
                if (!clock.hasWork()) {
                    Platform.runLater(() -> {
                        controlPanel.setStatus("Simulation Complete");
                        try { mutexManager.resetAll(); } catch (Throwable ignored) {}
                        refreshAll();
                    });
                }
            }, "sim-run");
            runThread.setDaemon(true);
            runThread.start();
        });

        controlPanel.setOnPause(() -> {
            paused = true;
            controlPanel.setStatus("Paused");
        });

        controlPanel.setOnQuantumChange(q -> {
            synchronized (simLock) {
                if (scheduler instanceof RoundRobinScheduler) {
                    ((RoundRobinScheduler) scheduler).setQuantum(q);
                    ((RoundRobinScheduler) scheduler).resetQuantum();
                    System.out.println("[Control] RR quantum set to " + q + " instructions");
                    controlPanel.setStatus("RR quantum = " + q);
                } else {
                    controlPanel.setStatus("Quantum applies to RR only");
                }
            }
        });

        controlPanel.setOnInstructionsPerTickChange(n -> {
            synchronized (simLock) {
                clock.setInstructionsPerTick(n);
                System.out.println("[Control] Instructions per tick set to " + n);
                controlPanel.setStatus("Instr/tick = " + n);
            }
        });

        controlPanel.setPrograms(processManager.getProgramFiles(),
                processManager.getArrivalTimesByProgram());

        controlPanel.setOnArrivalTimesChangeByProgram(arrivalTimesByProgram -> {
            synchronized (simLock) {
                boolean canChange = clock.getCurrentTime() == 0
                        && processManager.getAllProcesses().isEmpty()
                        && scheduler.getReadyQueue().isEmpty()
                        && scheduler.getBlockedQueue().isEmpty()
                        && clock.getRunningProcess() == null;
                if (!canChange) {
                    controlPanel.setStatus("Set arrivals before start (time 0)");
                    return;
                }
                processManager.setArrivalTimesByProgram(arrivalTimesByProgram);
                System.out.println("[Control] Arrival times updated: " + arrivalTimesByProgram);
                controlPanel.setStatus("Arrivals updated");
            }
        });

        controlPanel.setOnAlgorithmChange(algo -> {
            paused = true;
            Map<String, Integer> previousArrivals = controlPanel.getArrivalTimesByProgram();
            initializeComponents(algo);
            interpreter.setInputProvider(new GuiInputProvider(controlPanel));
            queuePanel  = new QueuePanel(scheduler);
            memoryPanel = new MemoryPanel(memory);
            mutexPanel  = new MutexPanel();
            buildCenter(root);
            VBox leftReset = new VBox(12, queuePanel, mutexPanel);
            leftReset.setPadding(new Insets(10));
            leftReset.setMinWidth(380);
            leftReset.setStyle("-fx-background-color: white; -fx-border-color: #dde; " +
                    "-fx-border-width: 0 1 0 0;");
            root.setLeft(leftReset);
            clock.setInstructionsPerTick(controlPanel.getInstructionsPerTickValue());
            controlPanel.setPrograms(processManager.getProgramFiles(),
                    processManager.getArrivalTimesByProgram());
            controlPanel.setArrivalTimesByProgram(previousArrivals);
            processManager.setArrivalTimesByProgram(controlPanel.getArrivalTimesByProgram());
            if (scheduler instanceof RoundRobinScheduler)
                controlPanel.setRRQuantumValue(((RoundRobinScheduler) scheduler).getQuantum());
            System.out.println("[Control] Scheduling algorithm changed to " + algo);
            controlPanel.setStatus("Reset: " + algo);
            controlPanel.updateClock(0);
            lastRunningPid = -1;
            refreshAll();
        });

        clock.setInstructionsPerTick(controlPanel.getInstructionsPerTickValue());
        processManager.setArrivalTimesByProgram(controlPanel.getArrivalTimesByProgram());

        buildCenter(root);
        root.setLeft(leftCol);
        root.setRight(controlPanel);

        Scene scene = new Scene(root, 1300, 800);
        primaryStage.setTitle("OS Simulation - CSEN 602");
        primaryStage.setScene(scene);
        primaryStage.show();

        refreshAll();
    }

    private void buildCenter(BorderPane root) {
        VBox centerCol = new VBox(10, memoryPanel, controlPanel.getLogSection());
        centerCol.setPadding(new Insets(10));
        centerCol.setFillWidth(true);
        VBox.setVgrow(controlPanel.getLogSection(), Priority.ALWAYS);
        root.setCenter(centerCol);
    }

    private void initializeComponents(String algorithm) {
        memory       = new Memory();
        mutexManager = new MutexManager();

        switch (algorithm) {
            case "HRRN":  scheduler = new HRRNScheduler(); break;
            case "MLFQ":  scheduler = new MLFQScheduler(); break;
            default:      scheduler = new RoundRobinScheduler(2);
        }

        DiskManager diskManager = new DiskManager();
        interpreter  = new Interpreter(mutexManager, scheduler);
        if (controlPanel != null)
            interpreter.setInputProvider(new GuiInputProvider(controlPanel));

        processManager = new ProcessManager(memory, diskManager, scheduler, mutexManager);

        clock = new Clock(scheduler, processManager, interpreter, memory);

        clock.setOnProcessFinished(p -> Platform.runLater(() ->
                controlPanel.setStatus("PID=" + p.getPid() + " (" + p.getProgramName() + ") finished")));

        clock.setOnTick(() -> Platform.runLater(() -> {
            try {
                synchronized (simLock) { refreshAll(); }
            } catch (Throwable t) {
                paused = true;
                if (controlPanel != null) controlPanel.setStatus("Error (see log)");
                t.printStackTrace();
            }
        }));
    }

    private void refreshAll() {
        Process running = clock.getRunningProcess();

        
        detectAndShowSwapEvents();

        if (memoryPanel  != null) memoryPanel.refresh();
        if (queuePanel   != null) queuePanel.refresh(running, processManager.getAllProcesses());
        if (mutexPanel   != null) mutexPanel.refresh(mutexManager);
        if (controlPanel != null) controlPanel.updateClock(clock.getCurrentTime());
    }

    

    private void detectAndShowSwapEvents() {
        if (processManager == null) return;
        StringBuilder swapped = new StringBuilder();
        for (Process p : processManager.getAllProcesses()) {
            if (p.isSwappedOut()) {
                if (swapped.length() > 0) swapped.append(", ");
                swapped.append("PID=").append(p.getPid());
            }
        }
        if (swapped.length() > 0) {
            String msg = "On disk: " + swapped;
            if (memoryPanel  != null) memoryPanel.showSwapNotification(msg);
            if (queuePanel   != null) queuePanel.showSwapEvent(msg);
        } else {
            if (memoryPanel  != null) memoryPanel.clearSwapNotification();
            if (queuePanel   != null) queuePanel.clearSwapEvent();
        }
    }
}
