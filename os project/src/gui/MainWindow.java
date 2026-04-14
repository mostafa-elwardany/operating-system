package gui;

import interpreter.Interpreter;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import main.Clock;
import memory.DiskManager;
import memory.Memory;
import mutex.MutexManager;
import process.ProcessManager;
import scheduler.*;

public class MainWindow extends Application {

    private Memory memory;
    private MutexManager mutexManager;
    private Scheduler scheduler;
    private ProcessManager processManager;
    private Interpreter interpreter;
    private Clock clock;

    private MemoryPanel memoryPanel;
    private QueuePanel queuePanel;
    private ControlPanel controlPanel;

    private Thread runThread;
    private volatile boolean paused = false;
    private final Object simLock = new Object();

    @Override
    public void start(Stage primaryStage) {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                System.err.println("[FATAL] Uncaught exception on thread: " + t.getName());
                e.printStackTrace();
            } catch (Throwable ignored) {
                // ignore
            }
        });

        initializeComponents("Round Robin");

        // ---- Layout ----
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #f4f6f9;");

        // Top header
        Label header = new Label("OS Simulation — GUC CSEN 602");
        header.setFont(Font.font("System", FontWeight.BOLD, 18));
        header.setTextFill(Color.web("#1a1a2e"));
        header.setPadding(new Insets(12, 16, 12, 16));
        header.setStyle("-fx-background-color: #d0e8ff; -fx-border-color: #a0c4e8; " +
                        "-fx-border-width: 0 0 1 0;");
        header.setMaxWidth(Double.MAX_VALUE);
        root.setTop(header);

        // Left: Queue panel
        queuePanel = new QueuePanel(scheduler);
        queuePanel.setMinWidth(320);
        queuePanel.setStyle("-fx-background-color: white; -fx-border-color: #dde; " +
                            "-fx-border-width: 0 1 0 0;");

        // Center: Memory panel
        memoryPanel = new MemoryPanel(memory);
        memoryPanel.setStyle("-fx-background-color: white;");

        // Right: Control panel
        controlPanel = new ControlPanel();
        controlPanel.setMinWidth(340);
        controlPanel.setStyle("-fx-background-color: #fafafa; -fx-border-color: #dde; " +
                              "-fx-border-width: 0 0 0 1;");

        // Wire control buttons
        controlPanel.setOnStep(() -> {
            if (!clock.hasWork()) {
                controlPanel.setStatus("All processes finished");
                return;
            }

            Thread stepThread = new Thread(() -> {
                try {
                    synchronized (simLock) {
                        clock.stepOnce();
                    }
                } catch (Throwable t) {
                    paused = true;
                    controlPanel.setStatus("Error (see log)");
                    System.err.println("[FATAL] Unhandled exception during Step at time " + clock.getCurrentTime());
                    t.printStackTrace();
                }
            }, "sim-step");
            stepThread.setDaemon(true);
            stepThread.start();
        });

        controlPanel.setOnRun(() -> {
            if (runThread != null && runThread.isAlive()) return;
            paused = false;
            controlPanel.setStatus("Running...");
            runThread = new Thread(() -> {
                while (!paused && clock.hasWork()) {
                    try {
                        synchronized (simLock) {
                            clock.stepOnce();
                        }
                    } catch (Throwable t) {
                        paused = true;
                        controlPanel.setStatus("Error (see log)");
                        System.err.println("[FATAL] Unhandled exception during Run at time " + clock.getCurrentTime());
                        t.printStackTrace();
                    }

                    try { Thread.sleep(600); } catch (InterruptedException ignored) {}
                }
                if (!clock.hasWork()) {
                    Platform.runLater(() -> controlPanel.setStatus("Simulation Complete"));
                }
            }, "sim-run");
            runThread.setDaemon(true);
            runThread.start();
        });

        controlPanel.setOnPause(() -> {
            paused = true;
            controlPanel.setStatus("Paused");
        });

        // RR quantum runtime control
        controlPanel.setOnQuantumChange(q -> {
            synchronized (simLock) {
                if (scheduler instanceof RoundRobinScheduler) {
                    ((RoundRobinScheduler) scheduler).setQuantum(q);
                    ((RoundRobinScheduler) scheduler).resetQuantum();
                    System.out.println("[SCHEDULER] RR quantum updated to " + q + " instructions/time-slice");
                    controlPanel.setStatus("RR quantum=" + q);
                } else {
                    controlPanel.setStatus("Quantum applies to RR only");
                }
            }
        });

        // Instructions-per-tick control
        controlPanel.setOnInstructionsPerTickChange(n -> {
            synchronized (simLock) {
                clock.setInstructionsPerTick(n);
                System.out.println("[CLOCK] Instructions per tick set to " + n);
                controlPanel.setStatus("Instr/tick=" + n);
            }
        });

        // Arrival-times control (only before starting)
        controlPanel.setOnArrivalTimesChange(times -> {
            synchronized (simLock) {
                boolean canChange = clock.getCurrentTime() == 0
                        && processManager.getAllProcesses().isEmpty()
                        && scheduler.getReadyQueue().isEmpty()
                        && scheduler.getBlockedQueue().isEmpty()
                        && clock.getRunningProcess() == null;

                if (!canChange) {
                    controlPanel.setStatus("Set arrivals before start (time=0)");
                    return;
                }

                processManager.setArrivalTimes(times);
                System.out.println("[PROCESS] Arrival times updated: P1=" + times[0] + ", P2=" + times[1] + ", P3=" + times[2]);
                controlPanel.setStatus("Arrivals updated");
            }
        });

        controlPanel.setOnAlgorithmChange(algo -> {
            paused = true;
            initializeComponents(algo);
            queuePanel = new QueuePanel(scheduler);
            memoryPanel = new MemoryPanel(memory);
            // Rebuild layout
            buildCenter(root);
            root.setLeft(queuePanel);

            // Re-apply current UI settings to the new simulation components
            clock.setInstructionsPerTick(controlPanel.getInstructionsPerTickValue());
            processManager.setArrivalTimes(controlPanel.getArrivalTimes());

            if (scheduler instanceof RoundRobinScheduler) {
                controlPanel.setRRQuantumValue(((RoundRobinScheduler) scheduler).getQuantum());
            }
            controlPanel.setStatus("Reset with " + algo);
            controlPanel.updateClock(0);
            refreshAll();
        });

        // Apply initial settings from UI
        clock.setInstructionsPerTick(controlPanel.getInstructionsPerTickValue());
        processManager.setArrivalTimes(controlPanel.getArrivalTimes());

        buildCenter(root);
        root.setLeft(queuePanel);
        root.setRight(controlPanel);

        Scene scene = new Scene(root, 1280, 780);
        primaryStage.setTitle("OS Simulation - CSEN 602");
        primaryStage.setScene(scene);
        primaryStage.show();

        refreshAll();
    }

    private void buildCenter(BorderPane root) {
        root.setCenter(memoryPanel);
    }

    private void initializeComponents(String algorithm) {
        memory = new Memory();
        mutexManager = new MutexManager();

        switch (algorithm) {
            case "HRRN":
                scheduler = new HRRNScheduler();
                break;
            case "MLFQ":
                scheduler = new MLFQScheduler();
                break;
            default:
                scheduler = new RoundRobinScheduler(2);
        }

        DiskManager diskManager = new DiskManager();
        interpreter = new Interpreter(mutexManager, scheduler);
        processManager = new ProcessManager(memory, diskManager, scheduler);
        clock = new Clock(scheduler, processManager, interpreter, memory);
        clock.setOnTick(() -> Platform.runLater(() -> {
            try {
                synchronized (simLock) {
                    refreshAll();
                }
            } catch (Throwable t) {
                paused = true;
                if (controlPanel != null) controlPanel.setStatus("Error (see log)");
                System.err.println("[FATAL] Unhandled exception during UI refresh at time " + clock.getCurrentTime());
                t.printStackTrace();
            }
        }));
    }

    private void refreshAll() {
        if (memoryPanel != null) memoryPanel.refresh();
        if (queuePanel != null)  queuePanel.refresh(clock.getRunningProcess());
        if (controlPanel != null) controlPanel.updateClock(clock.getCurrentTime());
    }
}
