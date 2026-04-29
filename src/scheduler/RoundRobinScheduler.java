package scheduler;

import process.Process;
import process.ProcessState;

public class RoundRobinScheduler extends Scheduler {
    private int quantum;
    private int instructionsExecuted;
    private Process currentProcess;
    private Process pendingRequeue;

    public RoundRobinScheduler(int quantum) {
        this.quantum = quantum;
        this.instructionsExecuted = 0;
        this.currentProcess = null;
        this.pendingRequeue = null;
    }

    @Override
    public Process selectNext() {
        
        if (pendingRequeue != null) {
            readyQueue.remove(pendingRequeue);
            readyQueue.add(pendingRequeue);
            pendingRequeue = null;
        }

        if (readyQueue.isEmpty()) return null;

        
        if (currentProcess != null && instructionsExecuted >= quantum) {
            instructionsExecuted = 0;
            if (readyQueue.contains(currentProcess)
                    && currentProcess.getPcb().getState() != ProcessState.BLOCKED) {
                readyQueue.remove(currentProcess);
                readyQueue.add(currentProcess);
            }
            currentProcess = null;
        }

        
        for (Process p : readyQueue) {
            if (p.getPcb().getState() != ProcessState.BLOCKED) {
                currentProcess = p;
                return p;
            }
        }
        return null;
    }

    public void instructionExecuted() { instructionsExecuted++; }
    public void resetQuantum() { instructionsExecuted = 0; }
    public int getInstructionsExecuted() { return instructionsExecuted; }
    public int getQuantum() { return quantum; }
    public void setQuantum(int q) { this.quantum = q; }
    public Process getCurrentProcess() { return currentProcess; }
    public boolean hasPendingRequeue() { return pendingRequeue != null; }
    public Process getPendingRequeue() { return pendingRequeue; }

    public void clearCurrent() {
        currentProcess = null;
        instructionsExecuted = 0;
    }

    public void onTimeSliceExpired(Process p) {
        instructionsExecuted = 0;
        if (p != null && readyQueue.contains(p)
                && p.getPcb().getState() != ProcessState.BLOCKED) {
            readyQueue.remove(p);
            pendingRequeue = p;
        }
        currentProcess = null;
    }

    public void onProcessBlocked(Process p) {
        if (p != null && p == currentProcess) { currentProcess = null; instructionsExecuted = 0; }
        if (p != null && p == pendingRequeue) pendingRequeue = null;
    }

    public void onProcessFinished(Process p) {
        if (p != null && p == currentProcess) { currentProcess = null; instructionsExecuted = 0; }
        if (p != null && p == pendingRequeue) pendingRequeue = null;
    }
}
