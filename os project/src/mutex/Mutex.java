package mutex;

import process.Process;

import java.util.LinkedList;
import java.util.Queue;

public class Mutex {
    private String name;
    private boolean locked;
    private Process owner;
    private Queue<Process> blockedQueue;

    public Mutex(String name) {
        this.name = name;
        this.locked = false;
        this.owner = null;
        this.blockedQueue = new LinkedList<>();
    }

    /**
     * Attempt to acquire the mutex.
     * Returns true if acquired, false if process is now blocked.
     */
    public synchronized boolean semWait(Process process) {
        if (!locked) {
            locked = true;
            owner = process;
            return true; // Acquired
        } else {
            blockedQueue.add(process);
            return false; // Blocked
        }
    }

    /**
     * Release the mutex.
     * Returns the next process to be unblocked, or null if queue is empty.
     */
    public synchronized Process semSignal() {
        if (!blockedQueue.isEmpty()) {
            Process next = blockedQueue.poll();
            owner = next;
            return next; // Hand lock directly to next
        } else {
            locked = false;
            owner = null;
            return null;
        }
    }

    public boolean isLocked() { return locked; }
    public Process getOwner() { return owner; }
    public Queue<Process> getBlockedQueue() { return blockedQueue; }
    public String getName() { return name; }

    @Override
    public String toString() {
        return "Mutex{" + name + ", locked=" + locked +
               ", owner=" + (owner != null ? "PID=" + owner.getPid() : "none") +
               ", waiting=" + blockedQueue.size() + "}";
    }
}
