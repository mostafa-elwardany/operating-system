package process;

import memory.DiskManager;
import memory.Memory;
import memory.MemoryWord;
import scheduler.Scheduler;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class ProcessManager {
    private Memory memory;
    private DiskManager diskManager;
    private Scheduler scheduler;
    private List<Process> allProcesses;
    private int nextPid = 1;

    // Predefined arrival times
    private static final int[] ARRIVAL_TIMES = {0, 1, 4};
    private static final String[] PROGRAM_FILES = {
        "programs/program1.txt",
        "programs/program2.txt",
        "programs/program3.txt"
    };

    public ProcessManager(Memory memory, DiskManager diskManager, Scheduler scheduler) {
        this.memory = memory;
        this.diskManager = diskManager;
        this.scheduler = scheduler;
        this.allProcesses = new ArrayList<>();
    }

    public void checkArrivals(int currentTime) {
        for (int i = 0; i < ARRIVAL_TIMES.length; i++) {
            if (ARRIVAL_TIMES[i] == currentTime) {
                createProcess(PROGRAM_FILES[i], currentTime);
            }
        }
    }

    public boolean hasFutureArrivals(int currentTime) {
        for (int t : ARRIVAL_TIMES) {
            if (t >= currentTime) return true;
        }
        return false;
    }

    private void createProcess(String filePath, int arrivalTime) {
        String[] instructions = readProgramFile(filePath);
        if (instructions == null) {
            System.err.println("[ERROR] Could not read program: " + filePath);
            return;
        }

        int needed = Process.PCB_SIZE + instructions.length + Process.VAR_SIZE;

        // Ensure we can allocate a CONTIGUOUS block (memory.allocate uses contiguous fit).
        int lowerBound = memory.allocate(needed);
        while (lowerBound == -1) {
            boolean swapped = swapOutProcess(needed);
            if (!swapped) break;
            lowerBound = memory.allocate(needed);
        }
        if (lowerBound == -1) {
            System.err.println("[ERROR] Could not allocate memory for new process from " + filePath);
            return;
        }

        Process process = new Process(nextPid++, instructions, memory, lowerBound, arrivalTime);
        allProcesses.add(process);
        scheduler.addToReadyQueue(process);

        System.out.println("[PROCESS] Created Process PID=" + process.getPid() +
                           " | Bounds=[" + lowerBound + "-" + process.getPcb().getUpperBound() + "]" +
                           " | Instructions=" + instructions.length);
        memory.printMemory();
    }

    private boolean swapOutProcess(int neededSize) {
        // Pick the first non-running ready process to swap out
        Process victim = scheduler.getSwapCandidate();
        if (victim == null) {
            System.err.println("[WARN] No process available to swap out!");
            return false;
        }

        if (victim.isSwappedOut()) {
            // Should not happen (scheduler filters), but keep it safe.
            return false;
        }

        System.out.println("[SWAP OUT] Swapping out Process PID=" + victim.getPid());
        diskManager.saveToDisk(victim.getPid(), memory.getWords(),
                victim.getPcb().getLowerBound(), victim.getPcb().getUpperBound());
        memory.free(victim.getPcb().getLowerBound(), victim.getPcb().getUpperBound());
        victim.setSwappedOut(true);
        System.out.println("[SWAP OUT] Process PID=" + victim.getPid() + " stored on disk: "
                + diskManager.getDiskFilePath(victim.getPid()));
        return true;
    }

    public boolean swapIn(Process process) {
        int needed = process.getPcb().getUpperBound() - process.getPcb().getLowerBound() + 1;

        // Ensure we can allocate a contiguous region for this process.
        int lowerBound = memory.allocate(needed);
        while (lowerBound == -1) {
            boolean swapped = swapOutProcess(needed);
            if (!swapped) break;
            lowerBound = memory.allocate(needed);
        }
        if (lowerBound == -1) {
            System.err.println("[ERROR] Could not swap in PID=" + process.getPid() + " (no contiguous space)");
            return false;
        }

        // Reload from disk
        Map<Integer, MemoryWord> loaded = diskManager.loadFromDisk(process.getPid());
        if (loaded == null || loaded.isEmpty()) {
            System.err.println("[ERROR] Disk image empty/missing for PID=" + process.getPid());
            memory.free(lowerBound, lowerBound + needed - 1);
            return false;
        }
        int oldLower = process.getPcb().getLowerBound();
        int shift = lowerBound - oldLower;

        for (Map.Entry<Integer, MemoryWord> entry : loaded.entrySet()) {
            int newIndex = entry.getKey() + shift;
            memory.write(newIndex, entry.getValue().getKey(), entry.getValue().getValue());
        }

        // Update process cached offsets + PCB bounds/PC to match the new allocation.
        process.relocate(lowerBound);

        diskManager.deleteFromDisk(process.getPid());
        process.setSwappedOut(false);
        System.out.println("[SWAP IN] Process PID=" + process.getPid() + " loaded back into memory at [" + lowerBound + "]");
        memory.printMemory();
        return true;
    }

    /**
     * Permanently terminate a finished process: remove from scheduler queues and
     * evict its memory/disk image.
     */
    public void terminate(Process process) {
        if (process == null) return;

        scheduler.removeFromReady(process);
        scheduler.removeFromBlocked(process);

        if (process.isSwappedOut()) {
            // Its memory is not resident; just delete its disk image.
            if (diskManager.isOnDisk(process.getPid())) {
                diskManager.deleteFromDisk(process.getPid());
            }
        } else {
            // Free its memory block.
            memory.free(process.getPcb().getLowerBound(), process.getPcb().getUpperBound());
        }

        process.setSwappedOut(false);
        System.out.println("[TERMINATE] PID=" + process.getPid() + " evicted from queues + memory/disk");
    }

    private String[] readProgramFile(String filePath) {
        List<String> lines = new ArrayList<>();
        Path resolved = resolvePath(filePath);
        try (BufferedReader br = new BufferedReader(new FileReader(resolved.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) lines.add(line);
            }
        } catch (IOException e) {
            System.err.println("[ERROR] Reading file " + resolved + " (from '" + filePath + "'): " + e.getMessage());
            return null;
        }
        return lines.toArray(new String[0]);
    }

    private Path resolvePath(String relativePath) {
        Path direct = Paths.get(relativePath);
        if (Files.exists(direct)) return direct;

        Path cwdRelative = Paths.get(System.getProperty("user.dir", ".")).resolve(relativePath).normalize();
        if (Files.exists(cwdRelative)) return cwdRelative;

        // Walk up a few parents to find a directory that contains the expected "programs" folder.
        Path base = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath();
        for (int i = 0; i < 6 && base != null; i++) {
            Path candidate = base.resolve(relativePath).normalize();
            if (Files.exists(candidate)) return candidate;

            // Common case when launched from src/main: try project-root-relative programs/
            Path programsCandidate = base.resolve("programs").resolve(Paths.get(relativePath).getFileName().toString());
            if (Files.exists(programsCandidate)) return programsCandidate.normalize();

            base = base.getParent();
        }

        // Fall back to original (will error with a clear message)
        return direct;
    }

    public List<Process> getAllProcesses() { return allProcesses; }
}
