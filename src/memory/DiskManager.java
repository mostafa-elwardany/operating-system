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
        } catch (IOException e) {
            System.err.println("[Disk Error] Save failed for PID=" + processId + ": " + e.getMessage());
            return;
        }

        
        System.out.println("[Disk] PID=" + processId + " swapped OUT -> " + filename);
        System.out.println("[Disk] Format stored on disk:");
        System.out.println("  PID=" + processId);
        System.out.println("  LOWER=" + lower + "  UPPER=" + upper);
        for (int i = lower; i <= upper; i++) {
            MemoryWord w = words[i];
            if (!w.isEmpty()) {
                System.out.println("  WORD:" + i + ":" + w.getKey() + ":" + w.getValue());
            }
        }
    }

    
    public Map<Integer, MemoryWord> loadFromDisk(int processId) {
        String filename = DISK_DIR + "process_" + processId + ".txt";
        Map<Integer, MemoryWord> result = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("WORD:")) {
                    String[] parts = line.split(":", 4);
                    if (parts.length < 4) continue;
                    int index = Integer.parseInt(parts[1].trim());
                    String key = parts[2];
                    Object value = parts[3].equals("null") ? null : parts[3];
result.put(index, new MemoryWord(key, value));
                }
            }
            System.out.println("[Disk] PID=" + processId + " loaded from disk (" + result.size() + " words)");
        } catch (IOException e) {
            System.err.println("[Disk Error] Load failed for PID=" + processId + ": " + e.getMessage());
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