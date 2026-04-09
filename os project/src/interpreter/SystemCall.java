package interpreter;

import mutex.MutexManager;
import process.Process;

import java.io.*;
import java.util.Scanner;

public class SystemCall {
    private MutexManager mutexManager;
    private static final Scanner scanner = new Scanner(System.in);

    public SystemCall(MutexManager mutexManager) {
        this.mutexManager = mutexManager;
    }

    // Print to screen (requires userOutput mutex)
    public void print(Process process, Object value) {
        System.out.println("[OUTPUT] PID=" + process.getPid() + " >> " + value);
    }

    // Take user input (requires userInput mutex)
    public String takeInput(Process process) {
        System.out.print("[INPUT] PID=" + process.getPid() + " - Please enter a value: ");
        return scanner.nextLine();
    }

    // Write to a file on disk (requires file mutex)
    public void writeFile(Process process, String filename, String data) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename, false))) {
            pw.print(data);
            System.out.println("[FILE WRITE] PID=" + process.getPid() + " wrote to '" + filename + "'");
        } catch (IOException e) {
            System.err.println("[FILE ERROR] PID=" + process.getPid() + " write failed: " + e.getMessage());
        }
    }

    // Read from a file on disk (requires file mutex)
    public String readFile(Process process, String filename) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
            System.out.println("[FILE READ] PID=" + process.getPid() + " read from '" + filename + "'");
        } catch (IOException e) {
            System.err.println("[FILE ERROR] PID=" + process.getPid() + " read failed: " + e.getMessage());
        }
        return sb.toString().trim();
    }

    // Print numbers from a to b (requires userOutput mutex)
    public void printFromTo(Process process, int a, int b) {
        StringBuilder sb = new StringBuilder();
        for (int i = a; i <= b; i++) {
            sb.append(i);
            if (i != b) sb.append(", ");
        }
        System.out.println("[OUTPUT] PID=" + process.getPid() + " >> " + sb);
    }
}
