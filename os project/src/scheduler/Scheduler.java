package scheduler;

import process.Process;
import process.ProcessState;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

public abstract class Scheduler {
    protected List<Process> readyQueue;
    protected List<Process> blockedQueue;

    public Scheduler() {
        this.readyQueue  = new LinkedList<>();
        this.blockedQueue = new LinkedList<>();
    }

    public abstract Process selectNext();

    public void addToReadyQueue(Process p) {
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        if (!readyQueue.contains(p)) readyQueue.add(p);
    }

    public void addToBlockedQueue(Process p) {
        // A blocked process must not remain in Ready.
        removeFromReady(p);
        p.getPcb().setState(ProcessState.BLOCKED);
        p.syncStateToMemory();
        if (!blockedQueue.contains(p)) blockedQueue.add(p);
    }

    public void moveFromBlockedToReady(Process p) {
        blockedQueue.remove(p);
        addToReadyQueue(p);
    }

    public void removeFromBlocked(Process p) {
        blockedQueue.remove(p);
    }

    public void removeFromReady(Process p) {
        readyQueue.remove(p);
    }

    // Increment waiting time for all ready (non-running) processes
    public void tickWaitingTimes(Process currentlyRunning) {
        for (Process p : readyQueue) {
            if (p != currentlyRunning) p.incrementWaitingTime();
        }
    }

    // Choose a process to swap out (first ready, non-running)
    public Process getSwapCandidate() {
        for (Process p : readyQueue) {
            if (p.isSwappedOut()) continue;
            if (p.getPcb().getState() == ProcessState.FINISHED) continue;
            if (p.getPcb().getState() != ProcessState.RUNNING) return p;
        }
        for (Process p : blockedQueue) {
            if (p.isSwappedOut()) continue;
            if (p.getPcb().getState() == ProcessState.FINISHED) continue;
            if (p.getPcb().getState() != ProcessState.RUNNING) return p;
        }
        return null;
    }

    public List<Process> getReadyQueue()   { return readyQueue; }
    public List<Process> getBlockedQueue() { return blockedQueue; }

    public void printQueues() {
        System.out.print("  Ready Queue : [");
        for (Process p : readyQueue) System.out.print(" PID=" + p.getPid() + "(" + p.getPcb().getState() + ")");
        System.out.println(" ]");
        System.out.print("  Blocked Queue: [");
        for (Process p : blockedQueue) System.out.print(" PID=" + p.getPid());
        System.out.println(" ]");
    }
}
