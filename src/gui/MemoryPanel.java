package gui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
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

    
    private Label swapStatusLabel;

    public MemoryPanel(Memory memory) {
        this.memory = memory;
        this.wordLabels = new Label[Memory.MEMORY_SIZE];
        buildUI();
    }

    private void buildUI() {
        setSpacing(6);
        setPadding(new Insets(10));

        HBox titleRow = new HBox(10);
        Label title = new Label("Memory  (40 words)");
        title.setFont(Font.font("Monospace", FontWeight.BOLD, 14));

        
        HBox legend = new HBox(10,
            legendItem("PCB", getColorForWord("PCB_")),
            legendItem("Instruction", getColorForWord("INSTR_")),
            legendItem("Variable", getColorForWord("VAR_")),
            legendItem("Empty", Color.web("#f5f5f5")));
        legend.setPadding(new Insets(2, 0, 0, 10));
        titleRow.getChildren().addAll(title, legend);

        
        swapStatusLabel = new Label("");
        swapStatusLabel.setFont(Font.font("Monospace", FontWeight.BOLD, 11));
        swapStatusLabel.setTextFill(Color.web("#7b2e00"));
        swapStatusLabel.setVisible(false);
        swapStatusLabel.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(4);

        for (int i = 0; i < Memory.MEMORY_SIZE; i++) {
            Label lbl = new Label();
            lbl.setMinWidth(150);
            lbl.setPrefWidth(150);
            lbl.setMinHeight(28);
            lbl.setFont(Font.font("Monospace", 10));
            lbl.setPadding(new Insets(2, 4, 2, 4));
            lbl.setBorder(new Border(new BorderStroke(Color.GRAY,
                    BorderStrokeStyle.SOLID, new CornerRadii(3), BorderWidths.DEFAULT)));
            wordLabels[i] = lbl;
            grid.add(lbl, i % COLS, i / COLS);
        }

        getChildren().addAll(titleRow, swapStatusLabel, grid);
        refresh();
    }

    private HBox legendItem(String name, Color color) {
        Region swatch = new Region();
        swatch.setMinSize(10, 10);
        swatch.setPrefSize(10, 10);
        swatch.setMaxSize(10, 10);
        swatch.setBackground(new Background(new BackgroundFill(color, new CornerRadii(2), Insets.EMPTY)));
        swatch.setBorder(new Border(new BorderStroke(Color.web("#b0b0b0"),
                BorderStrokeStyle.SOLID, new CornerRadii(2), new BorderWidths(1))));

        Label lbl = new Label(name);
        lbl.setFont(Font.font("Monospace", 10));
        lbl.setTextFill(Color.GRAY);
        return new HBox(4, swatch, lbl);
    }

    public void refresh() {
        MemoryWord[] words = memory.getWords();
        for (int i = 0; i < Memory.MEMORY_SIZE; i++) {
            MemoryWord w = words[i];
            if (w.isEmpty()) {
                wordLabels[i].setText("[" + String.format("%02d", i) + "] EMPTY");
                wordLabels[i].setBackground(new Background(
                        new BackgroundFill(Color.web("#f5f5f5"), new CornerRadii(3), Insets.EMPTY)));
                wordLabels[i].setTextFill(Color.LIGHTGRAY);
                wordLabels[i].setTooltip(null);
            } else {
                String key = w.getKey() != null ? w.getKey() : "";
                String val = w.getValue() != null ? w.getValue().toString() : "";
                
                String shortKey = key.length() > 12 ? key.substring(0, 10) + ".." : key;
                String shortVal = val.length() > 10 ? val.substring(0, 8) + ".." : val;
                wordLabels[i].setText("[" + String.format("%02d", i) + "] "
                        + shortKey + "=" + shortVal);

                Color bg = getColorForWord(key);
                wordLabels[i].setBackground(new Background(
                        new BackgroundFill(bg, new CornerRadii(3), Insets.EMPTY)));
                wordLabels[i].setTextFill(Color.web("#1a1a2e"));

                
                Tooltip tip = new Tooltip("[" + i + "] " + key + " = " + val);
                tip.setFont(Font.font("Monospace", 11));
                wordLabels[i].setTooltip(tip);
            }
        }
    }

    
    public void showSwapNotification(String msg) {
        swapStatusLabel.setText("\u21C4 " + msg);
        swapStatusLabel.setVisible(true);
        swapStatusLabel.setManaged(true);
        swapStatusLabel.setBackground(new Background(
                new BackgroundFill(Color.web("#ffe0c2"), new CornerRadii(4), Insets.EMPTY)));
        swapStatusLabel.setPadding(new Insets(3, 8, 3, 8));
    }

    public void clearSwapNotification() {
        swapStatusLabel.setVisible(false);
        swapStatusLabel.setManaged(false);
    }

    private Color getColorForWord(String key) {
        if (key.startsWith("PCB_"))   return Color.web("#aed9e0");  
        if (key.startsWith("INSTR_")) return Color.web("#ffd6a5");  
        if (key.startsWith("VAR_"))   return Color.web("#caffbf");  
        return Color.web("#e8e8e8");
    }
}
