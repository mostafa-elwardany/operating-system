package interpreter;

import mutex.MutexManager;
import process.Process;

import java.io.*;
import java.util.Scanner;

public class SystemCall {
    private MutexManager mutexManager;
    private InputProvider inputProvider;

    private static final Scanner scanner = new Scanner(System.in);

    public SystemCall(MutexManager mutexManager) {
        this.mutexManager = mutexManager;
        this.inputProvider = null;
    }

    public void setInputProvider(InputProvider provider) {
        this.inputProvider = provider;
    }

    
    public void print(Process process, Object value) {
        System.out.println("[Output] PID=" + process.getPid() + ": " + value);
    }

    
    public Object readMemory(Process process, int address) {
        try {
            return process.getMemory().readValue(address);
        } catch (IndexOutOfBoundsException e) {
            System.err.println("[Memory Read Error] PID=" + process.getPid() + " address=" + address);
            return null;
        }
    }

    
    public void writeMemory(Process process, int address, String key, Object value) {
        try {
            process.getMemory().write(address, key, value);
        } catch (IndexOutOfBoundsException e) {
            System.err.println("[Memory Write Error] PID=" + process.getPid() + " address=" + address);
        }
    }

    

    public String takeInput(Process process, String expectedType) {
        System.out.println("Please enter a value");   
        String prompt = "PID=" + process.getPid() + " - Enter a value"
                + ("integer".equals(expectedType) ? " (integer)" : "");

        if (inputProvider != null) {
            return inputProvider.readInput(prompt, expectedType == null ? "any" : expectedType);
        }

        
        while (true) {
            System.out.print("[Input] " + prompt + ": ");
            String value = scanner.nextLine().trim();
            if (value.isEmpty()) {
                System.err.println("[Input Error] Empty input. Try again.");
                continue;
            }
            if ("integer".equals(expectedType)) {
                try {
                    Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    System.err.println("[Input Error] Expected an integer, got: \"" + value + "\"");
                    continue;
                }
            }
            return value;
        }
    }

    public String takeInput(Process process) {
        return takeInput(process, "any");
    }

    
    public void writeFile(Process process, String filename, String data) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename, false))) {
            pw.print(data);
            System.out.println("[File] PID=" + process.getPid() + " wrote to '" + filename + "'");
        } catch (IOException e) {
            System.err.println("[File Error] PID=" + process.getPid()
                    + " write failed for '" + filename + "': " + e.getMessage());
        }
    }

    
    public String readFile(Process process, String filename) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
            System.out.println("[File] PID=" + process.getPid() + " read from '" + filename + "'");
        } catch (IOException e) {
            System.err.println("[File Error] PID=" + process.getPid()
                    + " read failed for '" + filename + "': " + e.getMessage());
        }
        return sb.toString().trim();
    }

    
    public void printFromTo(Process process, int a, int b) {
        StringBuilder sb = new StringBuilder();
        if (a <= b) {
            for (int i = a; i <= b; i++) {
                sb.append(i);
                if (i != b) sb.append(", ");
            }
        } else {
            
            for (int i = a; i >= b; i--) {
                sb.append(i);
                if (i != b) sb.append(", ");
            }
        }
        System.out.println("[Output] PID=" + process.getPid() + ": " + sb);
    }
}
