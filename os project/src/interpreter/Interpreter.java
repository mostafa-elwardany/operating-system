package interpreter;

import mutex.Mutex;
import mutex.MutexManager;
import process.Process;
import process.ProcessState;
import scheduler.Scheduler;

public class Interpreter {
    private SystemCall systemCall;
    private MutexManager mutexManager;
    private Scheduler scheduler;

    public Interpreter(MutexManager mutexManager, Scheduler scheduler) {
        this.mutexManager = mutexManager;
        this.systemCall = new SystemCall(mutexManager);
        this.scheduler = scheduler;
    }

    /**
     * Execute one instruction for a process.
     * Returns true if the process was blocked (and should be removed from CPU),
     * false if it continued normally.
     */
    public boolean executeInstruction(Process process) {
        String instruction = process.fetchInstruction();
        int pcSnapshot = process.getPcb().getProgramCounter();

        if (instruction == null) {
            System.out.println("[INTERPRETER] PID=" + process.getPid() + " has no more instructions.");
            return false;
        }

        try {
            String trimmed = instruction.trim();
            if (trimmed.isEmpty()) {
                System.err.println("[INTERPRETER] PID=" + process.getPid() + " | Empty instruction at PC=" + pcSnapshot + " (skipping)");
                process.advancePC();
                return false;
            }

            System.out.println("[EXEC] PID=" + process.getPid() + " | Instruction: " + trimmed);

            String[] parts = trimmed.split("\\s+", 3);
            String cmd = parts[0].toLowerCase();

            switch (cmd) {
                case "print":
                    handlePrint(process, parts);
                    break;
                case "assign":
                    handleAssign(process, parts);
                    break;
                case "writefile":
                    handleWriteFile(process, parts);
                    break;
                case "readfile":
                    handleReadFile(process, parts);
                    break;
                case "printfromto":
                    handlePrintFromTo(process, parts);
                    break;
                case "semwait":
                    return handleSemWait(process, parts);
                case "semsignal":
                    handleSemSignal(process, parts);
                    break;
                default:
                    System.err.println("[INTERPRETER] Unknown instruction: " + trimmed);
            }

            process.advancePC();
            return false; // Not blocked
        } catch (Throwable t) {
            throw new RuntimeException(
                    "Interpreter error for PID=" + process.getPid() +
                    " PC=" + pcSnapshot +
                    " Instruction='" + instruction + "'",
                    t
            );
        }
    }

    private void handlePrint(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[PRINT] Missing argument"); return; }
        String arg = parts[1];
        Object value = resolveValue(process, arg);
        systemCall.print(process, value);
    }

    private void handleAssign(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[ASSIGN] Missing arguments"); return; }
        String varName = parts[1];
        String valToken = parts[2];

        Object value;
        if (valToken.equalsIgnoreCase("input")) {
            System.out.println("[OUTPUT] Please enter a value");
            value = systemCall.takeInput(process);
        } 
        else if (valToken.toLowerCase().startsWith("readfile ")) {
        String filenameToken = valToken.split("\\s+", 2)[1];
        String filename = resolveValue(process, filenameToken).toString();
        value = systemCall.readFile(process, filename);
        }
        else {
            // Try integer parse, else store as string
            try { value = Integer.parseInt(valToken); }
            catch (NumberFormatException e) { value = valToken; }
        }
        process.setVariable(varName, value);
        System.out.println("[ASSIGN] PID=" + process.getPid() + " | " + varName + " = " + value);
    }

    private void handleWriteFile(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[WRITEFILE] Missing arguments"); return; }
        String filename = resolveValue(process, parts[1]).toString();
        String data = resolveValue(process, parts[2]).toString();
        systemCall.writeFile(process, filename, data);
    }

    private void handleReadFile(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[READFILE] Missing argument"); return; }
        String filename = resolveValue(process, parts[1]).toString();
        String content = systemCall.readFile(process, filename);
        // Store result in a variable named "readResult"
        process.setVariable("readResult", content);
    }

    private void handlePrintFromTo(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[PRINTFROMTO] Missing arguments"); return; }
        Object v1 = resolveValue(process, parts[1]);
        Object v2 = resolveValue(process, parts[2]);
        try {
            int a = Integer.parseInt(v1.toString());
            int b = Integer.parseInt(v2.toString());
            systemCall.printFromTo(process, a, b);
        } catch (NumberFormatException e) {
            System.err.println("[PRINTFROMTO] Non-integer values: " + v1 + ", " + v2);
        }
    }

    // Returns true if process was BLOCKED
    private boolean handleSemWait(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[SEMWAIT] Missing mutex name"); return false; }
        String mutexName = parts[1];
        Mutex mutex = mutexManager.getMutex(mutexName);
        if (mutex == null) { System.err.println("[SEMWAIT] Unknown mutex: " + mutexName); return false; }

        boolean acquired = mutex.semWait(process);
        if (!acquired) {
            // Process is blocked - do NOT advance PC so it retries when unblocked
            System.out.println("[MUTEX] PID=" + process.getPid() + " BLOCKED on " + mutexName);
            scheduler.addToBlockedQueue(process);
            return true; // Was blocked
        } else {
            System.out.println("[MUTEX] PID=" + process.getPid() + " acquired " + mutexName);
            process.advancePC();
            return false;
        }
    }

    private void handleSemSignal(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[SEMSIGNAL] Missing mutex name"); return; }
        String mutexName = parts[1];
        Mutex mutex = mutexManager.getMutex(mutexName);
        if (mutex == null) { System.err.println("[SEMSIGNAL] Unknown mutex: " + mutexName); return; }

        Process unblocked = mutex.semSignal();
        System.out.println("[MUTEX] PID=" + process.getPid() + " released " + mutexName);
        if (unblocked != null) {
            unblocked.advancePC(); // advance past the semWait instruction
            scheduler.moveFromBlockedToReady(unblocked);
            System.out.println("[MUTEX] PID=" + unblocked.getPid() + " UNBLOCKED from " + mutexName);

            // Scheduling event: show queues after unblocking
            System.out.println("[QUEUES]");
            scheduler.printQueues();
            if (scheduler instanceof scheduler.MLFQScheduler) {
                ((scheduler.MLFQScheduler) scheduler).printMLFQState();
            }
        }
    }

    // Resolve a token: if it matches a variable name, return its value; else return the token itself
    private Object resolveValue(Process process, String token) {
        Object val = process.getVariable(token);
        if (val != null && !val.toString().isEmpty()) return val;
        return token;
    }
}
