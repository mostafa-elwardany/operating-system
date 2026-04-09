package mutex;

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

    public void printStatus() {
        System.out.println("--- Mutex Status ---");
        for (Mutex m : mutexes.values()) {
            System.out.println("  " + m);
        }
    }
}
