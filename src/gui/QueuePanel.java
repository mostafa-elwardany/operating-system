package gui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import process.Process;
import process.ProcessState;
import scheduler.Scheduler;

import java.util.List;

public class QueuePanel extends VBox {
    private Scheduler scheduler;
    private VBox readyBox;
    private VBox blockedBox;
    private VBox allBox;
    private HBox runningBanner;
    private Label runningPidLabel;
    private Label runningInfoLabel;
    
    private Label swapEventLabel;

    public QueuePanel(Scheduler scheduler) {
        this.scheduler = scheduler;
        buildUI();
    }

    private void buildUI() {
        setSpacing(10);
        setPadding(new Insets(10));

        Label title = new Label("Process Queues");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));

        
        Label runningTitle = new Label("Currently Running:");
        runningTitle.setFont(Font.font("System", FontWeight.BOLD, 12));

        runningPidLabel = new Label("None");
        runningPidLabel.setFont(Font.font("Monospace", FontWeight.BOLD, 13));
        runningPidLabel.setTextFill(Color.web("#145214"));

        runningInfoLabel = new Label("");
        runningInfoLabel.setFont(Font.font("Monospace", 11));
        runningInfoLabel.setTextFill(Color.web("#1a5c1a"));

        VBox runningContent = new VBox(2, runningPidLabel, runningInfoLabel);

        runningBanner = new HBox(8, runningContent);
        runningBanner.setPadding(new Insets(6, 10, 6, 10));
        runningBanner.setBackground(new Background(
                new BackgroundFill(Color.web("#b7f0b7"), new CornerRadii(6), Insets.EMPTY)));
        runningBanner.setBorder(new Border(new BorderStroke(Color.web("#4caf50"),
                BorderStrokeStyle.SOLID, new CornerRadii(6), new BorderWidths(1.5))));
        runningBanner.setMaxWidth(Double.MAX_VALUE);

        
        swapEventLabel = new Label("");
        swapEventLabel.setFont(Font.font("Monospace", FontWeight.BOLD, 11));
        swapEventLabel.setTextFill(Color.web("#7b2e00"));
        swapEventLabel.setPadding(new Insets(4, 8, 4, 8));
        swapEventLabel.setBackground(new Background(
                new BackgroundFill(Color.web("#ffe0c2"), new CornerRadii(5), Insets.EMPTY)));
        swapEventLabel.setBorder(new Border(new BorderStroke(Color.web("#e67e22"),
                BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));
        swapEventLabel.setVisible(false);
        swapEventLabel.setManaged(false);

        
        Label readyTitle = new Label("Ready Queue:");
        readyTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        readyBox = new VBox(3);
        readyBox.setPadding(new Insets(4));
        readyBox.setBorder(new Border(new BorderStroke(Color.STEELBLUE,
                BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));

        
        Label blockedTitle = new Label("Blocked Queue:");
        blockedTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        blockedBox = new VBox(3);
        blockedBox.setPadding(new Insets(4));
        blockedBox.setBorder(new Border(new BorderStroke(Color.FIREBRICK,
                BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));

        
        Label allTitle = new Label("All Processes:");
        allTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        allBox = new VBox(3);
        allBox.setPadding(new Insets(4));
        allBox.setBorder(new Border(new BorderStroke(Color.web("#888"),
            BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));

        getChildren().addAll(
                title,
                runningTitle, runningBanner, swapEventLabel,
                readyTitle, readyBox,
            blockedTitle, blockedBox,
            allTitle, allBox
        );
    }

    
        public void refresh(Process running, List<Process> allProcesses) {
        
            Process pendingRequeue = null;
            if (scheduler instanceof scheduler.RoundRobinScheduler) {
                pendingRequeue = ((scheduler.RoundRobinScheduler) scheduler).getPendingRequeue();
            }
            final Process pendingRequeueFinal = pendingRequeue;
        if (running != null) {
            runningPidLabel.setText("PID=" + running.getPid()
                    + "  |  " + running.getProgramName());
            runningInfoLabel.setText("State=" + running.getPcb().getState()
                    + "  PC=" + running.getPcb().getProgramCounter()
                    + "  Wait=" + running.getWaitingTime());
            runningBanner.setBackground(new Background(
                    new BackgroundFill(Color.web("#b7f0b7"), new CornerRadii(6), Insets.EMPTY)));
        } else {
            runningPidLabel.setText("None (CPU idle)");
            runningInfoLabel.setText("");
            runningBanner.setBackground(new Background(
                    new BackgroundFill(Color.web("#f0f0f0"), new CornerRadii(6), Insets.EMPTY)));
        }

        
        readyBox.getChildren().clear();
        List<Process> ready = scheduler.getReadyQueue();
        if (ready.isEmpty()) {
            readyBox.getChildren().add(new Label("  (empty)"));
        } else {
            for (Process p : ready) {
                readyBox.getChildren().add(makeProcessChip(p,
                        p == running ? Color.web("#b7f0b7") : Color.web("#d0e8ff"),
                        p.isSwappedOut()));
            }
        }
        if (pendingRequeueFinal != null && !ready.contains(pendingRequeueFinal)) {
            readyBox.getChildren().add(makePendingRequeueChip(pendingRequeueFinal));
        }

        
        blockedBox.getChildren().clear();
        List<Process> blocked = scheduler.getBlockedQueue();
        if (blocked.isEmpty()) {
            blockedBox.getChildren().add(new Label("  (empty)"));
        } else {
            for (Process p : blocked) {
                blockedBox.getChildren().add(makeProcessChip(p,
                        Color.web("#ffd0d0"), p.isSwappedOut()));
            }
        }

        
        allBox.getChildren().clear();
        if (allProcesses == null || allProcesses.isEmpty()) {
            allBox.getChildren().add(new Label("  (empty)"));
        } else {
            allProcesses.stream()
                    .sorted((a, b) -> Integer.compare(a.getPid(), b.getPid()))
                        .forEach(p -> allBox.getChildren().add(
                            makeAllProcessChip(p, running, pendingRequeueFinal)));
        }
    }

    
    public void showSwapEvent(String message) {
        swapEventLabel.setText("\u21C4 " + message);
        swapEventLabel.setVisible(true);
        swapEventLabel.setManaged(true);
    }

    public void clearSwapEvent() {
        swapEventLabel.setVisible(false);
        swapEventLabel.setManaged(false);
        swapEventLabel.setText("");
    }

    private Label makeProcessChip(Process p, Color bg, boolean swappedOut) {
        String swapTag = swappedOut ? " [ON DISK]" : "";
        String text = String.format("  PID=%-2d  %-8s  PC=%-3d  Wait=%d%s",
                p.getPid(), p.getPcb().getState(),
                p.getPcb().getProgramCounter(), p.getWaitingTime(), swapTag);
        Label lbl = new Label(text);
        lbl.setFont(Font.font("Monospace", 11));
        lbl.setPadding(new Insets(3, 6, 3, 6));
        Color finalBg = swappedOut ? Color.web("#fff3cd") : bg;
        lbl.setBackground(new Background(
                new BackgroundFill(finalBg, new CornerRadii(4), Insets.EMPTY)));
        if (swappedOut) {
            lbl.setBorder(new Border(new BorderStroke(Color.web("#e0a800"),
                    BorderStrokeStyle.DASHED, new CornerRadii(4), BorderWidths.DEFAULT)));
        }
        return lbl;
    }

    private Label makeAllProcessChip(Process p, Process running, Process pendingRequeue) {
        String location = getLocationLabel(p, running, pendingRequeue);
        String text = String.format("  PID=%-2d  %-9s  PC=%-3d  Wait=%d",
                p.getPid(), location, p.getPcb().getProgramCounter(), p.getWaitingTime());
        Label lbl = new Label(text);
        lbl.setFont(Font.font("Monospace", 11));
        lbl.setPadding(new Insets(3, 6, 3, 6));
        lbl.setBackground(new Background(
                new BackgroundFill(Color.web("#f7f7f7"), new CornerRadii(4), Insets.EMPTY)));
        return lbl;
    }

    private String getLocationLabel(Process p, Process running, Process pendingRequeue) {
        if (p.isSwappedOut()) return "ON_DISK";
        if (running != null && p == running) return "RUNNING";
        if (pendingRequeue != null && p == pendingRequeue) return "REQUEUE";
        ProcessState state = p.getPcb().getState();
        if (state == ProcessState.BLOCKED) return "BLOCKED";
        if (state == ProcessState.READY) return "READY";
        if (state == ProcessState.FINISHED) return "FINISHED";
        return state.toString();
    }

    private Label makePendingRequeueChip(Process p) {
        String text = String.format("  PID=%-2d  REQUEUE  PC=%-3d  Wait=%d",
                p.getPid(), p.getPcb().getProgramCounter(), p.getWaitingTime());
        Label lbl = new Label(text);
        lbl.setFont(Font.font("Monospace", 11));
        lbl.setPadding(new Insets(3, 6, 3, 6));
        lbl.setBackground(new Background(
                new BackgroundFill(Color.web("#fff3cd"), new CornerRadii(4), Insets.EMPTY)));
        lbl.setBorder(new Border(new BorderStroke(Color.web("#e0a800"),
                BorderStrokeStyle.DASHED, new CornerRadii(4), BorderWidths.DEFAULT)));
        return lbl;
    }
}
