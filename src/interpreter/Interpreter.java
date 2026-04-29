package interpreter;

import memory.Memory;
import memory.MemoryWord;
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

    public void setInputProvider(InputProvider provider) {
        this.systemCall.setInputProvider(provider);
    }

    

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
                System.err.println("[INTERPRETER] PID=" + process.getPid()
                        + " | Empty instruction at PC=" + pcSnapshot + " (skipping)");
                process.advancePC();
                return false;
            }

            System.out.println("[Run] PID=" + process.getPid() + " | " + trimmed);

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
            return false;

        } catch (Throwable t) {
            throw new RuntimeException(
                    "Interpreter error for PID=" + process.getPid()
                    + " PC=" + pcSnapshot + " Instruction='" + instruction + "'", t);
        }
    }

    
    
    

    private void handlePrint(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[PRINT] Missing argument"); return; }
        Object value = resolveValue(process, parts[1]);
        systemCall.print(process, value);
    }

    private void handleAssign(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[ASSIGN] Missing arguments"); return; }
        String varName  = parts[1];
        String valToken = parts[2];

        Object value;

        if (valToken.trim().equalsIgnoreCase("input")) {
            
            String expectedType = inferExpectedType(process, varName);
            value = systemCall.takeInput(process, expectedType);

        } else if (valToken.trim().toLowerCase().startsWith("readfile ")) {
            
            String filenameToken = valToken.trim().substring("readfile ".length()).trim();
            String filename = resolveValue(process, filenameToken).toString();
            value = systemCall.readFile(process, filename);

        } else {
            
            try { value = Integer.parseInt(valToken.trim()); }
            catch (NumberFormatException e) { value = valToken.trim(); }
        }

        process.setVariable(varName, value);
        System.out.println("[Assign] PID=" + process.getPid() + " | " + varName + " = " + value);
    }

    private void handleWriteFile(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[WRITEFILE] Missing arguments"); return; }
        String filename = resolveValue(process, parts[1]).toString();
        String data     = resolveValue(process, parts[2]).toString();
        systemCall.writeFile(process, filename, data);
    }

    private void handleReadFile(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[READFILE] Missing argument"); return; }
        String filename = resolveValue(process, parts[1]).toString();
        String content  = systemCall.readFile(process, filename);
        
        process.setVariable(parts[1], content);
    }

    private void handlePrintFromTo(Process process, String[] parts) {
        if (parts.length < 3) { System.err.println("[PRINTFROMTO] Missing arguments"); return; }
        Object v1 = resolveValue(process, parts[1]);
        Object v2 = resolveValue(process, parts[2]);
        try {
            int a = Integer.parseInt(v1.toString().trim());
            int b = Integer.parseInt(v2.toString().trim());
            systemCall.printFromTo(process, a, b);
        } catch (NumberFormatException e) {
            System.err.println("[PRINTFROMTO] Non-integer values: " + v1 + ", " + v2);
        }
    }

    
    private boolean handleSemWait(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[SEMWAIT] Missing mutex name"); return false; }
        String mutexName = parts[1];
        Mutex mutex = mutexManager.getMutex(mutexName);
        if (mutex == null) {
            System.err.println("[SEMWAIT] Unknown mutex: " + mutexName);
            return false;
        }

        boolean acquired = mutex.semWait(process);
        if (!acquired) {
            System.out.println("[Lock] PID=" + process.getPid() + " blocked on " + mutexName);
            System.out.println("[Locks] " + mutexManager.formatStatusLine());
            scheduler.addToBlockedQueue(process);
            return true; 
        } else {
            System.out.println("[Lock] PID=" + process.getPid() + " acquired " + mutexName);
            System.out.println("[Locks] " + mutexManager.formatStatusLine());
            process.advancePC();
            return false;
        }
    }

    private void handleSemSignal(Process process, String[] parts) {
        if (parts.length < 2) { System.err.println("[SEMSIGNAL] Missing mutex name"); return; }
        String mutexName = parts[1];
        Mutex mutex = mutexManager.getMutex(mutexName);
        if (mutex == null) {
            System.err.println("[SEMSIGNAL] Unknown mutex: " + mutexName);
            return;
        }

        Process unblocked = mutex.semSignal();
        System.out.println("[Lock] PID=" + process.getPid() + " released " + mutexName);
        if (unblocked != null) {
            unblocked.advancePC(); 
            scheduler.moveFromBlockedToReady(unblocked);
            System.out.println("[Lock] PID=" + unblocked.getPid() + " unblocked from " + mutexName);
            System.out.println("[Queues]");
            scheduler.printQueues();
            if (scheduler instanceof scheduler.MLFQScheduler) {
                ((scheduler.MLFQScheduler) scheduler).printMLFQState();
            }
        }
        System.out.println("[Locks] " + mutexManager.formatStatusLine());
    }

    
    
    

    

    private Object resolveValue(Process process, String token) {
        Object val = process.getVariable(token);
        if (val != null && !val.toString().isEmpty()) return val;
        return token;
    }

    

    private String inferExpectedType(Process process, String varName) {
        Memory memory = process.getMemory();
        int instrStart = process.getInstructionStart();
        int instrCount = process.getInstructionCount();
        int currentPc  = process.getPcb().getProgramCounter();

        for (int addr = currentPc + 1; addr < instrStart + instrCount; addr++) {
            MemoryWord word = memory.read(addr);
            if (word == null) continue;
            Object val = word.getValue();
            if (val == null) continue;

            String instr  = val.toString().trim();
            if (instr.isEmpty()) continue;
            String[] tokens = instr.split("\\s+");
            String cmd = tokens[0].toLowerCase();

            switch (cmd) {
                case "printfromto":
                    if (tokens.length >= 3
                            && (tokens[1].equals(varName) || tokens[2].equals(varName)))
                        return "integer";
                    break;
                case "writefile":
                    if (tokens.length >= 3
                            && (tokens[1].equals(varName) || tokens[2].equals(varName)))
                        return "string";
                    break;
                case "readfile":
                    if (tokens.length >= 2 && tokens[1].equals(varName))
                        return "string";
                    break;
            }
        }
        return "any";
    }
}
