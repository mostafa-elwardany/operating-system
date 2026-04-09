package scheduler;

import process.Process;
import process.ProcessState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public class MLFQScheduler extends Scheduler {
    private static final int NUM_QUEUES = 4;
    private List<Queue<Process>> queues;
    private int[] quantums; // quantum[i] = 2^i
    private int[] instructionsExecuted;
    private Process currentProcess;
    private int currentLevel;
    private Map<Integer, Integer> processLevel; // PID -> queue level

    public MLFQScheduler() {
        queues = new ArrayList<>();
        quantums = new int[NUM_QUEUES];
        instructionsExecuted = new int[NUM_QUEUES];
        processLevel = new HashMap<>();

        for (int i = 0; i < NUM_QUEUES; i++) {
            queues.add(new LinkedList<>());
            quantums[i] = (int) Math.pow(2, i); // 1, 2, 4, 8
        }
        currentProcess = null;
        currentLevel = 0;
    }

    @Override
    public void addToReadyQueue(Process p) {
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        // New processes start in queue 0
        processLevel.putIfAbsent(p.getPid(), 0);
        int level = processLevel.get(p.getPid());
        level = Math.max(0, Math.min(level, NUM_QUEUES - 1));
        if (!queues.get(level).contains(p)) queues.get(level).add(p);
        if (!readyQueue.contains(p)) readyQueue.add(p);
    }

    @Override
    public Process selectNext() {
        // Find highest priority (lowest index) non-empty queue
        for (int i = 0; i < NUM_QUEUES; i++) {
            Queue<Process> q = queues.get(i);
            if (!q.isEmpty()) {
                // Check if current process still has quantum remaining at this level
                if (currentProcess != null && queues.get(currentLevel).contains(currentProcess)) {
                    if (instructionsExecuted[currentLevel] < quantums[currentLevel]) {
                        return currentProcess;
                    }
                }
                // Pick next from this queue
                for (Process p : q) {
                    if (p.getPcb().getState() != ProcessState.BLOCKED) {
                        currentProcess = p;
                        currentLevel = i;
                        processLevel.put(p.getPid(), i);
                        return p;
                    }
                }
            }
        }
        return null;
    }

    public void instructionExecuted(Process p) {
        instructionsExecuted[currentLevel]++;

        // Check if quantum exhausted → demote
        if (instructionsExecuted[currentLevel] >= quantums[currentLevel]) {
            instructionsExecuted[currentLevel] = 0;
            queues.get(currentLevel).remove(p);

            int nextLevel = Math.min(currentLevel + 1, NUM_QUEUES - 1);
            queues.get(nextLevel).add(p);
            processLevel.put(p.getPid(), nextLevel);
            System.out.println("[MLFQ] PID=" + p.getPid() + " demoted from Q" + currentLevel + " to Q" + nextLevel);
            currentProcess = null;
        }
    }

    @Override
    public void moveFromBlockedToReady(Process p) {
        blockedQueue.remove(p);
        // Re-enter at the same level it was in when it got blocked.
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        int level = processLevel.getOrDefault(p.getPid(), 0);
        level = Math.max(0, Math.min(level, NUM_QUEUES - 1));
        if (!queues.get(level).contains(p)) queues.get(level).add(p);
        if (!readyQueue.contains(p)) readyQueue.add(p);
    }

    public void clearCurrent() {
        currentProcess = null;
        // Do not reset per-level counters globally; they are per-level.
    }

    @Override
    public void removeFromReady(Process p) {
        readyQueue.remove(p);
        for (Queue<Process> q : queues) q.remove(p);
    }

    public int getCurrentLevel() { return currentLevel; }

    public int getCurrentQuantum() {
        return quantums[currentLevel];
    }

    public void printMLFQState() {
        System.out.println("  --- MLFQ State ---");
        for (int i = 0; i < NUM_QUEUES; i++) {
            System.out.print("  Q" + i + " (q=" + quantums[i] + "): [");
            for (Process p : queues.get(i)) System.out.print(" PID=" + p.getPid());
            System.out.println(" ]");
        }
    }
}
