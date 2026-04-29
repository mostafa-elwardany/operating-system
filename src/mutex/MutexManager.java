package mutex;

import process.Process;
import process.ProcessState;
import scheduler.Scheduler;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MutexManager {
    public static final String USER_INPUT  = "userInput";
    public static final String USER_OUTPUT = "userOutput";
    public static final String FILE        = "file";

    private Map<String, Mutex> mutexes;

    public MutexManager() {
        mutexes = new HashMap<>();
        mutexes.put(USER_INPUT,  new Mutex(USER_INPUT));
        mutexes.put(USER_OUTPUT, new Mutex(USER_OUTPUT));
        mutexes.put(FILE,        new Mutex(FILE));
    }

    public Mutex getMutex(String name) {
        return mutexes.get(name);
    }

    public Map<String, Mutex> getAllMutexes() {
        return Collections.unmodifiableMap(mutexes);
    }

    public String formatStatusLine() {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Mutex m : mutexes.values()) {
            if (!first) sb.append(" | ");
            first = false;
            String owner = (m.getOwner() != null) ? ("PID=" + m.getOwner().getPid()) : "none";
            sb.append(m.getName()).append(": ")
              .append(m.isLocked() ? "locked" : "free")
              .append(" (owner=").append(owner)
              .append(", wait=").append(m.getBlockedQueue().size()).append(")");
        }
        return sb.toString();
    }

    public void printStatus() {
        System.out.println("--- Mutex Status ---");
        for (Mutex m : mutexes.values()) System.out.println("  " + m);
    }

    

    public void onProcessTerminated(Process process, Scheduler scheduler) {
        if (process == null) return;

        for (Mutex m : mutexes.values()) {
            
            m.getBlockedQueue().remove(process);
            
            m.getBlockedQueue().removeIf(p ->
                    p == null || p.getPcb() == null
                    || p.getPcb().getState() == ProcessState.FINISHED);

            
            if (m.getOwner() == process) {
                Process unblocked = m.semSignal();
                if (unblocked != null && scheduler != null) {
                    unblocked.advancePC(); 
                    scheduler.moveFromBlockedToReady(unblocked);
                }
            }
        }
    }

    public void resetAll() {
        for (Mutex m : mutexes.values()) m.reset();
    }
}
