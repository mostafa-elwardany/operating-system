package scheduler;

import process.Process;
import process.ProcessState;

import java.util.LinkedList;
import java.util.List;

public abstract class Scheduler {
    protected List<Process> readyQueue;
    protected List<Process> blockedQueue;

    public Scheduler() {
        this.readyQueue   = new LinkedList<>();
        this.blockedQueue = new LinkedList<>();
    }

    public abstract Process selectNext();

    public void addToReadyQueue(Process p) {
        p.getPcb().setState(ProcessState.READY);
        p.syncStateToMemory();
        if (!readyQueue.contains(p)) readyQueue.add(p);
    }

    public void addToBlockedQueue(Process p) {
        removeFromReady(p);
        p.getPcb().setState(ProcessState.BLOCKED);
        p.syncStateToMemory();
        if (!blockedQueue.contains(p)) blockedQueue.add(p);
    }

    public void moveFromBlockedToReady(Process p) {
        blockedQueue.remove(p);
        addToReadyQueue(p);
    }

    public void removeFromBlocked(Process p) { blockedQueue.remove(p); }
    public void removeFromReady(Process p)   { readyQueue.remove(p); }

    
    public void tickWaitingTimes(Process currentlyRunning) {
        for (Process p : readyQueue) {
            if (p != currentlyRunning) p.incrementWaitingTime();
        }
    }

    

    public Process getSwapCandidate() {
        for (Process p : blockedQueue) {
            if (!p.isSwappedOut() && p.getPcb().getState() != ProcessState.FINISHED) return p;
        }
        for (Process p : readyQueue) {
            if (!p.isSwappedOut()
                    && p.getPcb().getState() != ProcessState.FINISHED
                    && p.getPcb().getState() != ProcessState.RUNNING) return p;
        }
        return null;
    }

    public List<Process> getReadyQueue()   { return readyQueue; }
    public List<Process> getBlockedQueue() { return blockedQueue; }

    public void printQueues() {
        System.out.print("  Ready   : [");
        for (Process p : readyQueue)
            System.out.print(" PID=" + p.getPid() + "(" + p.getPcb().getState() + ")");
        System.out.println(" ]");
        System.out.print("  Blocked : [");
        for (Process p : blockedQueue) System.out.print(" PID=" + p.getPid());
        System.out.println(" ]");
    }
}
