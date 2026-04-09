package gui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import memory.Memory;
import memory.MemoryWord;

public class MemoryPanel extends VBox {
    private Memory memory;
    private Label[] wordLabels;
    private static final int COLS = 4;

    public MemoryPanel(Memory memory) {
        this.memory = memory;
        this.wordLabels = new Label[Memory.MEMORY_SIZE];
        buildUI();
    }

    private void buildUI() {
        setSpacing(6);
        setPadding(new Insets(10));

        Label title = new Label("Memory (40 words)");
        title.setFont(Font.font("Monospace", FontWeight.BOLD, 14));
        getChildren().add(title);

        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(4);

        for (int i = 0; i < Memory.MEMORY_SIZE; i++) {
            Label lbl = new Label();
            lbl.setMinWidth(140);
            lbl.setPrefWidth(140);
            lbl.setMinHeight(28);
            lbl.setFont(Font.font("Monospace", 10));
            lbl.setPadding(new Insets(2, 4, 2, 4));
            lbl.setBorder(new Border(new BorderStroke(Color.GRAY,
                    BorderStrokeStyle.SOLID, new CornerRadii(3), BorderWidths.DEFAULT)));
            wordLabels[i] = lbl;
            grid.add(lbl, i % COLS, i / COLS);
        }

        getChildren().add(grid);
        refresh();
    }

    public void refresh() {
        MemoryWord[] words = memory.getWords();
        for (int i = 0; i < Memory.MEMORY_SIZE; i++) {
            MemoryWord w = words[i];
            if (w.isEmpty()) {
                wordLabels[i].setText("[" + i + "] EMPTY");
                wordLabels[i].setBackground(new Background(
                        new BackgroundFill(Color.web("#f0f0f0"), new CornerRadii(3), Insets.EMPTY)));
                wordLabels[i].setTextFill(Color.GRAY);
            } else {
                String key = w.getKey() != null ? w.getKey() : "";
                String val = w.getValue() != null ? w.getValue().toString() : "";
                wordLabels[i].setText("[" + i + "] " + shortenKey(key) + "=" + val);

                Color bg = getColorForWord(key);
                wordLabels[i].setBackground(new Background(
                        new BackgroundFill(bg, new CornerRadii(3), Insets.EMPTY)));
                wordLabels[i].setTextFill(Color.web("#1a1a2e"));
            }
        }
    }

    private Color getColorForWord(String key) {
        if (key.startsWith("PCB_")) return Color.web("#aed9e0");
        if (key.startsWith("INSTR_")) return Color.web("#ffd6a5");
        if (key.startsWith("VAR_")) return Color.web("#caffbf");
        return Color.web("#e0e0e0");
    }

    private String shortenKey(String key) {
        if (key.length() > 12) return key.substring(0, 10) + "..";
        return key;
    }
}
