package scheduler;

import process.Process;
import process.ProcessState;

import java.util.*;

public class MLFQScheduler extends Scheduler {
    private static final int NUM_QUEUES = 4;
    private List<Queue<Process>> queues;
    private int[] quantums;
    private int[] instructionsExecuted;
    private Process currentProcess;
    private int currentLevel;
    private Map<Integer, Integer> processLevel; 

    public MLFQScheduler() {
        queues = new ArrayList<>();
        quantums = new int[NUM_QUEUES];
        instructionsExecuted = new int[NUM_QUEUES];
        processLevel = new HashMap<>();

        for (int i = 0; i < NUM_QUEUES; i++) {
            queues.add(new LinkedList<>());
            quantums[i] = (int) Math.pow(2, i); 
        }
        currentProcess = null;
        currentLevel = 0;
    }

    @Override
    public void addToReadyQueue(Process p) {
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        processLevel.putIfAbsent(p.getPid(), 0);
        int level = Math.max(0, Math.min(processLevel.get(p.getPid()), NUM_QUEUES - 1));
        if (!queues.get(level).contains(p)) queues.get(level).add(p);
        if (!readyQueue.contains(p)) readyQueue.add(p);
    }

    @Override
    public Process selectNext() {
        for (int i = 0; i < NUM_QUEUES; i++) {
            Queue<Process> q = queues.get(i);
            if (!q.isEmpty()) {
                
                if (currentProcess != null && queues.get(currentLevel).contains(currentProcess)
                        && instructionsExecuted[currentLevel] < quantums[currentLevel]) {
                    return currentProcess;
                }
                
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
        if (instructionsExecuted[currentLevel] >= quantums[currentLevel]) {
            instructionsExecuted[currentLevel] = 0;
            queues.get(currentLevel).remove(p);
            int nextLevel = Math.min(currentLevel + 1, NUM_QUEUES - 1);
            queues.get(nextLevel).add(p);
            processLevel.put(p.getPid(), nextLevel);
            System.out.println("[MLFQ] PID=" + p.getPid()
                    + " demoted Q" + currentLevel + " -> Q" + nextLevel);
            currentProcess = null;
        }
    }

    @Override
    public void moveFromBlockedToReady(Process p) {
        blockedQueue.remove(p);
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        for (Queue<Process> q : queues) q.remove(p);
        processLevel.put(p.getPid(), 0);
        queues.get(0).add(p);
        if (!readyQueue.contains(p)) readyQueue.add(p);
        System.out.println("[MLFQ] PID=" + p.getPid() + " unblocked -> reset to Q0 (highest priority)");
    }

    @Override
    public void removeFromReady(Process p) {
        readyQueue.remove(p);
        for (Queue<Process> q : queues) q.remove(p);
    }

    public void clearCurrent() { currentProcess = null; }
    public boolean isCurrentNull() { return currentProcess == null; }
    public int getCurrentLevel() { return currentLevel; }
    public int getCurrentQuantum() { return quantums[currentLevel]; }

    public void printMLFQState() {
        System.out.println("  --- MLFQ Queues ---");
        for (int i = 0; i < NUM_QUEUES; i++) {
            System.out.print("  Q" + i + " (q=" + quantums[i] + "): [");
            for (Process p : queues.get(i)) System.out.print(" PID=" + p.getPid());
            System.out.println(" ]");
        }
    }
}
