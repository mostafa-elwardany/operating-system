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
    private Label runningLabel;

    public QueuePanel(Scheduler scheduler) {
        this.scheduler = scheduler;
        buildUI();
    }

    private void buildUI() {
        setSpacing(10);
        setPadding(new Insets(10));

        Label title = new Label("Process Queues");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));

        // Running process
        Label runningTitle = new Label("Currently Running:");
        runningTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        runningLabel = new Label("None");
        runningLabel.setPadding(new Insets(4, 8, 4, 8));
        runningLabel.setBackground(new Background(
                new BackgroundFill(Color.web("#90ee90"), new CornerRadii(5), Insets.EMPTY)));
        runningLabel.setFont(Font.font("Monospace", 11));

        // Ready queue
        Label readyTitle = new Label("Ready Queue:");
        readyTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        readyBox = new VBox(3);
        readyBox.setPadding(new Insets(4));
        readyBox.setBorder(new Border(new BorderStroke(Color.STEELBLUE,
                BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));

        // Blocked queue
        Label blockedTitle = new Label("Blocked Queue:");
        blockedTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
        blockedBox = new VBox(3);
        blockedBox.setPadding(new Insets(4));
        blockedBox.setBorder(new Border(new BorderStroke(Color.FIREBRICK,
                BorderStrokeStyle.SOLID, new CornerRadii(5), BorderWidths.DEFAULT)));

        getChildren().addAll(title, runningTitle, runningLabel,
                readyTitle, readyBox, blockedTitle, blockedBox);
    }

    public void refresh(Process running) {
        // Update running
        if (running != null) {
            runningLabel.setText("PID=" + running.getPid() + "  |  PC=" +
                    running.getPcb().getProgramCounter());
        } else {
            runningLabel.setText("None");
        }

        // Update ready queue
        readyBox.getChildren().clear();
        List<Process> ready = scheduler.getReadyQueue();
        if (ready.isEmpty()) {
            readyBox.getChildren().add(new Label("  (empty)"));
        } else {
            for (Process p : ready) {
                readyBox.getChildren().add(makeProcessChip(p, Color.web("#d0e8ff")));
            }
        }

        // Update blocked queue
        blockedBox.getChildren().clear();
        List<Process> blocked = scheduler.getBlockedQueue();
        if (blocked.isEmpty()) {
            blockedBox.getChildren().add(new Label("  (empty)"));
        } else {
            for (Process p : blocked) {
                blockedBox.getChildren().add(makeProcessChip(p, Color.web("#ffd0d0")));
            }
        }
    }

    private Label makeProcessChip(Process p, Color bg) {
        String text = String.format("  PID=%-2d  State=%-8s  PC=%d  Wait=%d",
                p.getPid(), p.getPcb().getState(), p.getPcb().getProgramCounter(), p.getWaitingTime());
        Label lbl = new Label(text);
        lbl.setFont(Font.font("Monospace", 11));
        lbl.setPadding(new Insets(3, 6, 3, 6));
        lbl.setBackground(new Background(
                new BackgroundFill(bg, new CornerRadii(4), Insets.EMPTY)));
        return lbl;
    }
}
