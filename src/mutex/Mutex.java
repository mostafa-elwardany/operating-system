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

    
    public synchronized boolean semWait(Process process) {
    if (!locked) {
        locked = true;
        owner = process;
        return true;
    } else {
        if (!blockedQueue.contains(process)) {
            blockedQueue.add(process);
        }
        return false;
    }
}
    
    public synchronized Process semSignal() {
        if (!blockedQueue.isEmpty()) {
            Process next = blockedQueue.poll();
            owner = next;
            return next;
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

    public synchronized void reset() {
        locked = false;
        owner = null;
        blockedQueue.clear();
    }

    @Override
    public String toString() {
        return "Mutex{" + name + ", locked=" + locked
                + ", owner=" + (owner != null ? "PID=" + owner.getPid() : "none")
                + ", waiting=" + blockedQueue.size() + "}";
    }
}