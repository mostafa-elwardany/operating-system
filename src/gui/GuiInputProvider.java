package gui;

import interpreter.InputProvider;
import javafx.application.Platform;

import java.util.concurrent.SynchronousQueue;

public class GuiInputProvider implements InputProvider {
    private final ControlPanel controlPanel;
    private final SynchronousQueue<String> channel = new SynchronousQueue<>();

    public GuiInputProvider(ControlPanel controlPanel) {
        this.controlPanel = controlPanel;
    }

    @Override
    public String readInput(String prompt, String expectedType) {
        final long requestId = System.nanoTime();
        
        Platform.runLater(() -> controlPanel.showInputPrompt(prompt, expectedType, value -> {
            try {
                channel.put(value);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, requestId));

        
        try {
            String value = channel.take();
            Platform.runLater(() -> controlPanel.hideInputPrompt(requestId));
            return value;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Platform.runLater(() -> controlPanel.hideInputPrompt(requestId));
            return "";
        }
    }
}
