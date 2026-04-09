package scheduler;

import process.Process;
import process.ProcessState;

public class RoundRobinScheduler extends Scheduler {
    private int quantum; // instructions per time slice
    private int instructionsExecuted;
    private Process currentProcess;

    public RoundRobinScheduler(int quantum) {
        this.quantum = quantum;
        this.instructionsExecuted = 0;
        this.currentProcess = null;
    }

    @Override
    public Process selectNext() {
        if (readyQueue.isEmpty()) return null;

        // If current process used up its quantum, rotate it to end
        if (currentProcess != null && instructionsExecuted >= quantum) {
            instructionsExecuted = 0;
            if (readyQueue.contains(currentProcess) &&
                currentProcess.getPcb().getState() != ProcessState.BLOCKED) {
                readyQueue.remove(currentProcess);
                readyQueue.add(currentProcess); // move to end
            }
            currentProcess = null;
        }

        // Pick the first READY process
        for (Process p : readyQueue) {
            if (p.getPcb().getState() != ProcessState.BLOCKED) {
                currentProcess = p;
                return p;
            }
        }
        return null;
    }

    public void instructionExecuted() {
        instructionsExecuted++;
    }

    public void resetQuantum() {
        instructionsExecuted = 0;
    }

    public int getInstructionsExecuted() { return instructionsExecuted; }
    public int getQuantum() { return quantum; }
    public void setQuantum(int q) { this.quantum = q; }
    public Process getCurrentProcess() { return currentProcess; }
    public void clearCurrent() { currentProcess = null; instructionsExecuted = 0; }

    /**
     * Immediately enforce RR rotation when a time slice expires so the printed queues
     * match the scheduling event (process moved to end of Ready).
     */
    public void onTimeSliceExpired(Process p) {
        instructionsExecuted = 0;
        if (p != null && readyQueue.contains(p) && p.getPcb().getState() != ProcessState.BLOCKED) {
            readyQueue.remove(p);
            readyQueue.add(p);
        }
        currentProcess = null;
    }

    public void onProcessBlocked(Process p) {
        // If the currently tracked process blocks mid-quantum, stop tracking it.
        if (p != null && p == currentProcess) {
            currentProcess = null;
            instructionsExecuted = 0;
        }
    }

    public void onProcessFinished(Process p) {
        if (p != null && p == currentProcess) {
            currentProcess = null;
            instructionsExecuted = 0;
        }
    }
}
