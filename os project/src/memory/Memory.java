package memory;

import java.util.ArrayList;
import java.util.List;

public class Memory {
    public static final int MEMORY_SIZE = 40;
    private MemoryWord[] words;

    public Memory() {
        words = new MemoryWord[MEMORY_SIZE];
        for (int i = 0; i < MEMORY_SIZE; i++) {
            words[i] = new MemoryWord();
        }
    }

    // Allocate a contiguous block for a process
    // Layout per process: [PCB fields (4)] [instructions (n)] [variables (3)]
    public int allocate(int size) {
        int count = 0;
        int start = -1;
        for (int i = 0; i < MEMORY_SIZE; i++) {
            if (words[i].isEmpty()) {
                if (start == -1) start = i;
                count++;
                if (count == size) return start;
            } else {
                start = -1;
                count = 0;
            }
        }
        return -1; // Not enough contiguous space
    }

    public void write(int index, String key, Object value) {
        if (index < 0 || index >= MEMORY_SIZE)
            throw new IndexOutOfBoundsException("Memory index out of bounds: " + index);
        words[index].setKey(key);
        words[index].setValue(value);
    }

    public MemoryWord read(int index) {
        if (index < 0 || index >= MEMORY_SIZE)
            throw new IndexOutOfBoundsException("Memory index out of bounds: " + index);
        return words[index];
    }

    public Object readValue(int index) {
        return words[index].getValue();
    }

    public void free(int lowerBound, int upperBound) {
        for (int i = lowerBound; i <= upperBound; i++) {
            words[i].clear();
        }
    }

    public int freeWordsCount() {
        int count = 0;
        for (MemoryWord w : words) {
            if (w.isEmpty()) count++;
        }
        return count;
    }

    public List<int[]> getOccupiedBlocks() {
        // Returns list of [start, end] pairs for each occupied block
        List<int[]> blocks = new ArrayList<>();
        boolean inBlock = false;
        int start = -1;
        for (int i = 0; i < MEMORY_SIZE; i++) {
            if (!words[i].isEmpty() && !inBlock) {
                inBlock = true;
                start = i;
            } else if (words[i].isEmpty() && inBlock) {
                blocks.add(new int[]{start, i - 1});
                inBlock = false;
            }
        }
        if (inBlock) blocks.add(new int[]{start, MEMORY_SIZE - 1});
        return blocks;
    }

    public MemoryWord[] getWords() {
        return words;
    }

    public void printMemory() {
        System.out.println("========== MEMORY STATE ==========");
        for (int i = 0; i < MEMORY_SIZE; i++) {
            System.out.printf("  [%02d] %s%n", i, words[i]);
        }
        System.out.println("Free words: " + freeWordsCount() + "/" + MEMORY_SIZE);
        System.out.println("==================================");
    }
}
