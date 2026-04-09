package main;

import gui.MainWindow;
import javafx.application.Application;

public class OSKernel {
    public static void main(String[] args) {
        // Launch the JavaFX GUI — this bootstraps the entire simulation
        Application.launch(MainWindow.class, args);
    }
}
