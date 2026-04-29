package process;

import memory.DiskManager;
import memory.Memory;
import memory.MemoryWord;
import mutex.MutexManager;
import scheduler.Scheduler;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.*;

public class ProcessManager {
    private Memory memory;
    private DiskManager diskManager;
    private Scheduler scheduler;
    private MutexManager mutexManager;
    private List<Process> allProcesses;
    private int nextPid = 1;

    private List<String> programFiles;
    private int[] arrivalTimes;
    private boolean[] arrived;

    public ProcessManager(Memory memory, DiskManager diskManager,
                          Scheduler scheduler, MutexManager mutexManager) {
        this.memory = memory;
        this.diskManager = diskManager;
        this.scheduler = scheduler;
        this.mutexManager = mutexManager;
        this.allProcesses = new ArrayList<>();

        this.programFiles = discoverProgramFiles();
        this.arrivalTimes = defaultArrivalTimes(programFiles.size());
        this.arrived = new boolean[programFiles.size()];
    }

    public void checkArrivals(int currentTime) {
        int n = Math.min(programFiles.size(), arrivalTimes.length);
        for (int i = 0; i < n; i++) {
            if (!arrived[i] && arrivalTimes[i] == currentTime) {
                createProcess(programFiles.get(i), currentTime);
                arrived[i] = true;
            }
        }
    }

    public boolean hasFutureArrivals(int currentTime) {
        for (int i = 0; i < Math.min(programFiles.size(), arrivalTimes.length); i++) {
            if (!arrived[i] && arrivalTimes[i] >= currentTime) return true;
        }
        return false;
    }

    public void setArrivalTimes(int[] arrivalTimes) {
        if (arrivalTimes == null || arrivalTimes.length == 0) return;
        int n = Math.min(arrivalTimes.length, programFiles.size());
        int[] sanitized = new int[n];
        for (int i = 0; i < n; i++) sanitized[i] = Math.max(0, arrivalTimes[i]);
        this.arrivalTimes = sanitized;
        this.arrived = new boolean[Math.max(programFiles.size(), n)];
    }

    public void setArrivalTimesByProgram(Map<String, Integer> arrivalTimesByProgram) {
        if (arrivalTimesByProgram == null || arrivalTimesByProgram.isEmpty()) return;
        int n = programFiles.size();
        int[] sanitized = new int[n];
        for (int i = 0; i < n; i++) {
            String program = programFiles.get(i);
            Integer t = arrivalTimesByProgram.get(program);
            sanitized[i] = (t != null) ? Math.max(0, t) : defaultArrivalTime(i);
        }
        this.arrivalTimes = sanitized;
        this.arrived = new boolean[n];
    }

    public int[] getArrivalTimes() { return arrivalTimes.clone(); }

    public Map<String, Integer> getArrivalTimesByProgram() {
        Map<String, Integer> map = new LinkedHashMap<>();
        int n = Math.min(programFiles.size(), arrivalTimes.length);
        for (int i = 0; i < n; i++) map.put(programFiles.get(i), arrivalTimes[i]);
        return map;
    }

    public List<String> getProgramFiles() {
        return Collections.unmodifiableList(programFiles);
    }

    private void createProcess(String filePath, int arrivalTime) {
        String[] instructions = readProgramFile(filePath);
        if (instructions == null) {
            System.err.println("[ERROR] Could not read program: " + filePath);
            return;
        }

        int needed = Process.PCB_SIZE + instructions.length + Process.VAR_SIZE;

        int lowerBound = memory.allocate(needed);
        while (lowerBound == -1) {
            boolean swapped = swapOutProcess();
            if (!swapped) break;
            lowerBound = memory.allocate(needed);
        }
        if (lowerBound == -1) {
            System.err.println("[ERROR] Not enough memory for process from " + filePath);
            return;
        }

        Process process = new Process(nextPid++, filePath, instructions, memory, lowerBound, arrivalTime);
        allProcesses.add(process);
        scheduler.addToReadyQueue(process);

        System.out.println("[Arrival] " + process.getProgramName()
                + " -> PID=" + process.getPid()
                + " | Bounds=[" + lowerBound + "-" + process.getPcb().getUpperBound() + "]"
                + " | Instructions=" + instructions.length);
        memory.printMemory();
    }

    

    private boolean swapOutProcess() {
        Process victim = scheduler.getSwapCandidate();
        if (victim == null) {
            System.err.println("[WARN] No process available to swap out!");
            return false;
        }
        if (victim.isSwappedOut()) return false;

        System.out.println("[Swap Out] PID=" + victim.getPid());
        diskManager.saveToDisk(victim.getPid(), memory.getWords(),
                victim.getPcb().getLowerBound(), victim.getPcb().getUpperBound());
        memory.free(victim.getPcb().getLowerBound(), victim.getPcb().getUpperBound());
        victim.setSwappedOut(true);
        return true;
    }

    public boolean swapIn(Process process) {
        int needed = process.getPcb().getUpperBound() - process.getPcb().getLowerBound() + 1;

        int lowerBound = memory.allocate(needed);
        while (lowerBound == -1) {
            boolean swapped = swapOutProcess();
            if (!swapped) break;
            lowerBound = memory.allocate(needed);
        }
        if (lowerBound == -1) {
            System.err.println("[ERROR] Could not swap in PID=" + process.getPid());
            return false;
        }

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

        process.relocate(lowerBound);
        diskManager.deleteFromDisk(process.getPid());
        process.setSwappedOut(false);
        System.out.println("[Swap In] PID=" + process.getPid() + " at [" + lowerBound + "]");
        memory.printMemory();
        return true;
    }

    public void terminate(Process process) {
        if (process == null) return;

        scheduler.removeFromReady(process);
        scheduler.removeFromBlocked(process);

        if (mutexManager != null) {
            mutexManager.onProcessTerminated(process, scheduler);
            System.out.println("[Locks] " + mutexManager.formatStatusLine());
        }

        if (process.isSwappedOut()) {
            if (diskManager.isOnDisk(process.getPid()))
                diskManager.deleteFromDisk(process.getPid());
        } else {
            memory.free(process.getPcb().getLowerBound(), process.getPcb().getUpperBound());
        }
        process.setSwappedOut(false);
        System.out.println("[Process] PID=" + process.getPid() + " terminated and memory freed.");
    }

    private static int defaultArrivalTime(int index) {
        if (index == 0) return 0;
        if (index == 1) return 1;
        if (index == 2) return 4;
        return 4 + (index - 2);
    }

    private static int[] defaultArrivalTimes(int n) {
        n = Math.max(0, n);
        int[] times = new int[n];
        for (int i = 0; i < n; i++) times[i] = defaultArrivalTime(i);
        return times;
    }

    

    private static List<String> discoverProgramFiles() {
        java.io.File dir = new java.io.File("programs");
        java.io.File[] files = dir.listFiles((d, name) ->
                name != null && name.toLowerCase().endsWith(".txt"));

        if (files == null || files.length == 0) {
            return new ArrayList<>(Arrays.asList(
                    "programs/program1.txt",
                    "programs/program2.txt",
                    "programs/program3.txt"
            ));
        }

        
        Arrays.sort(files, (a, b) -> {
            int na = extractNumber(a.getName());
            int nb = extractNumber(b.getName());
            if (na != nb) return Integer.compare(na, nb);
            return a.getName().compareToIgnoreCase(b.getName());
        });

        List<String> result = new ArrayList<>();
        for (java.io.File f : files) result.add("programs/" + f.getName());
        return result;
    }

    
    private static int extractNumber(String name) {
        String base = name.replaceAll("\\.[^.]+$", ""); 
        String digits = base.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return Integer.MAX_VALUE;
        try { return Integer.parseInt(digits); }
        catch (NumberFormatException e) { return Integer.MAX_VALUE; }
    }

    private String[] readProgramFile(String filePath) {
        List<String> lines = new ArrayList<>();
        
        java.io.InputStream is = ProcessManager.class.getClassLoader().getResourceAsStream(filePath);
        if (is == null) {
            try {
                is = new java.io.FileInputStream(filePath);
            } catch (java.io.FileNotFoundException e) {
                System.err.println("[ERROR] Program file not found: '" + filePath + "'");
                return null;
            }
        }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) lines.add(line);
            }
        } catch (IOException e) {
            System.err.println("[ERROR] Reading '" + filePath + "': " + e.getMessage());
            return null;
        }
        return lines.toArray(new String[0]);
    }

    public List<Process> getAllProcesses() { return allProcesses; }
}
