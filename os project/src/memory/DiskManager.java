package memory;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

public class DiskManager {
    private static final String DISK_DIR = "disk/";

    public DiskManager() {
        File dir = new File(DISK_DIR);
        if (!dir.exists()) dir.mkdirs();
    }

    // Save a process memory block to disk as a text file
    public void saveToDisk(int processId, MemoryWord[] words, int lower, int upper) {
        String filename = DISK_DIR + "process_" + processId + ".txt";
        try (PrintWriter pw = new PrintWriter(new FileWriter(filename))) {
            pw.println("PID=" + processId);
            pw.println("LOWER=" + lower);
            pw.println("UPPER=" + upper);
            for (int i = lower; i <= upper; i++) {
                MemoryWord w = words[i];
                if (!w.isEmpty()) {
                    pw.println("WORD:" + i + ":" + w.getKey() + ":" + w.getValue());
                }
            }
            System.out.println("[DISK] Process " + processId + " saved to disk (" + filename + ")");
            System.out.println("[DISK FORMAT] Contents of " + filename + ":");
            System.out.println("  PID=" + processId);
            System.out.println("  LOWER=" + lower);
            System.out.println("  UPPER=" + upper);
            for (int i = lower; i <= upper; i++) {
                MemoryWord w = words[i];
                if (!w.isEmpty()) {
                    System.out.println("  WORD:" + i + ":" + w.getKey() + ":" + w.getValue());
                }
            }
        } catch (IOException e) {
            System.err.println("[DISK ERROR] Failed to save process " + processId + ": " + e.getMessage());
        }
    }

    // Load process memory back from disk, returns map of index->MemoryWord
    public Map<Integer, MemoryWord> loadFromDisk(int processId) {
        String filename = DISK_DIR + "process_" + processId + ".txt";
        Map<Integer, MemoryWord> result = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("WORD:")) {
                    String[] parts = line.split(":", 4);
                    int index = Integer.parseInt(parts[1]);
                    String key = parts[2];
                    String value = parts[3];
                    result.put(index, new MemoryWord(key, value));
                }
            }
            System.out.println("[DISK] Process " + processId + " loaded from disk.");
        } catch (IOException e) {
            System.err.println("[DISK ERROR] Failed to load process " + processId + ": " + e.getMessage());
        }
        return result;
    }

    public boolean isOnDisk(int processId) {
        return new File(DISK_DIR + "process_" + processId + ".txt").exists();
    }

    public void deleteFromDisk(int processId) {
        File f = new File(DISK_DIR + "process_" + processId + ".txt");
        if (f.exists()) f.delete();
    }

    public String getDiskFilePath(int processId) {
        return DISK_DIR + "process_" + processId + ".txt";
    }
}
