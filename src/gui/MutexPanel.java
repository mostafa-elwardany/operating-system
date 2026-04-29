package gui;

import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;
import mutex.Mutex;
import mutex.MutexManager;

import java.util.Map;

public class MutexPanel extends VBox {
    private final VBox listBox;

    public MutexPanel() {
        setSpacing(8);
        setPadding(new Insets(10));

        Label title = new Label("Resource Locks (Mutexes)");
        title.setFont(Font.font("System", FontWeight.BOLD, 14));
        title.setTextFill(Color.web("#20314f"));

        listBox = new VBox(6);
        listBox.setPadding(new Insets(6));
        listBox.setBackground(new Background(
                new BackgroundFill(Color.web("#f7f8fb"), new CornerRadii(8), Insets.EMPTY)));
        listBox.setBorder(new Border(new BorderStroke(Color.web("#d5dbe7"),
                BorderStrokeStyle.SOLID, new CornerRadii(8), BorderWidths.DEFAULT)));

        getChildren().addAll(title, listBox);
    }

    public void refresh(MutexManager mutexManager) {
        listBox.getChildren().clear();
        Map<String, Mutex> all = mutexManager.getAllMutexes();
        if (all.isEmpty()) {
            listBox.getChildren().add(new Label("(no resources)"));
            return;
        }

        for (Mutex m : all.values()) {
            String owner   = (m.getOwner() != null) ? ("PID=" + m.getOwner().getPid()) : "none";
            String waiting = m.getBlockedQueue().isEmpty() ? "" :
                    "  |  waiting: " + m.getBlockedQueue().stream()
                        .map(p -> "PID=" + p.getPid())
                        .reduce("", (a, b) -> a.isEmpty() ? b : a + ", " + b);
            String status  = m.isLocked() ? "LOCKED" : "free";
            String text    = String.format("%-12s  %-6s  owner=%-8s%s",
                    m.getName(), status, owner, waiting);

            Label row = new Label(text);
            row.setFont(Font.font("Consolas", 11));
            row.setPadding(new Insets(5, 8, 5, 8));
            Color bg = m.isLocked() ? Color.web("#ffe5e5") : Color.web("#e8fff1");
            Color border = m.isLocked() ? Color.web("#e57373") : Color.web("#66bb6a");
            row.setBackground(new Background(
                    new BackgroundFill(bg, new CornerRadii(6), Insets.EMPTY)));
            row.setBorder(new Border(new BorderStroke(border,
                    BorderStrokeStyle.SOLID, new CornerRadii(6), new BorderWidths(1))));

            FadeTransition ft = new FadeTransition(Duration.millis(180), row);
            ft.setFromValue(0.0);
            ft.setToValue(1.0);
            ft.play();

            listBox.getChildren().add(row);
        }
    }
}
