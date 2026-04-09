package process;

import memory.Memory;
import memory.MemoryWord;
import memory.PCB;

public class Process {
    private PCB pcb;
    private Memory memory;
    private int instructionStart; // index in memory where code starts
    private int instructionCount;
    private int variableStart;    // index where variables start
    private int arrivalTime;
    private int burstTime;        // total instructions
    private int waitingTime;
    private boolean swappedOut;

    // PCB occupies 4 words at lowerBound: pid, state, pc, bounds
    public static final int PCB_SIZE = 4;
    public static final int VAR_SIZE = 3;

    public Process(int pid, String[] instructions, Memory memory, int lowerBound, int arrivalTime) {
        this.memory = memory;
        this.arrivalTime = arrivalTime;
        this.burstTime = instructions.length;
        this.waitingTime = 0;
        this.swappedOut = false;

        // Layout: [pcb words (4)] [instruction words (n)] [variable words (3)]
        int pcbStart = lowerBound;
        this.instructionStart = lowerBound + PCB_SIZE;
        this.instructionCount = instructions.length;
        this.variableStart = instructionStart + instructionCount;

        int upperBound = lowerBound + PCB_SIZE + instructionCount + VAR_SIZE - 1;
        this.pcb = new PCB(pid, lowerBound, upperBound);
        this.pcb.setProgramCounter(instructionStart);

        // Write PCB to memory
        memory.write(pcbStart,     "PCB_PID_" + pid,    pid);
        memory.write(pcbStart + 1, "PCB_STATE_" + pid,  ProcessState.READY.toString());
        memory.write(pcbStart + 2, "PCB_PC_" + pid,     instructionStart);
        memory.write(pcbStart + 3, "PCB_BOUNDS_" + pid, lowerBound + "-" + upperBound);

        // Write instructions to memory
        for (int i = 0; i < instructions.length; i++) {
            memory.write(instructionStart + i, "INSTR_" + pid + "_" + i, instructions[i]);
        }

        // Variable slots (initially empty placeholders)
        for (int i = 0; i < VAR_SIZE; i++) {
            memory.write(variableStart + i, "VAR_" + pid + "_" + i, "");
        }
    }

    public String fetchInstruction() {
        if (swappedOut) return null;
        int pc = pcb.getProgramCounter();
        if (pc < instructionStart || pc >= instructionStart + instructionCount) return null;
        MemoryWord word = memory.read(pc);
        if (word == null) return null;
        Object value = word.getValue();
        return value == null ? "" : value.toString();
    }

    public void advancePC() {
        pcb.incrementPC();
        syncPCToMemory();
    }

    public boolean hasMoreInstructions() {
        return pcb.getProgramCounter() < instructionStart + instructionCount;
    }

    public void setVariable(String name, Object value) {
        if (swappedOut) {
            System.err.println("[WARN] PID=" + getPid() + " is swapped out; cannot write variables until swapped in.");
            return;
        }
        // Find existing slot or first empty one
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            String key = w.getKey();
            if (key != null && key.startsWith("VAR_") && w.getValue() != null) {
                // check if value matches variable name stored elsewhere
            }
            // Use custom naming: store as "VAR_name"
            if (key != null && key.equals("VAR_" + pcb.getProcessId() + "_name_" + name)) {
                memory.write(i, "VAR_" + pcb.getProcessId() + "_name_" + name, value);
                return;
            }
        }
        // Write to first slot with empty value
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            if (w.getValue() == null || w.getValue().equals("")) {
                memory.write(i, "VAR_" + pcb.getProcessId() + "_name_" + name, value);
                return;
            }
        }
        System.err.println("[WARN] No variable slot available for PID=" + pcb.getProcessId());
    }

    public Object getVariable(String name) {
        if (swappedOut) return null;
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            if (w.getKey() != null && w.getKey().equals("VAR_" + pcb.getProcessId() + "_name_" + name)) {
                return w.getValue();
            }
        }
        return null;
    }

    public void syncStateToMemory() {
        if (swappedOut) return;
        memory.write(pcb.getLowerBound() + 1, "PCB_STATE_" + pcb.getProcessId(), pcb.getState().toString());
    }

    public void syncPCToMemory() {
        if (swappedOut) return;
        memory.write(pcb.getLowerBound() + 2, "PCB_PC_" + pcb.getProcessId(), pcb.getProgramCounter());
    }

    /**
     * Relocate this process's memory block to a new lower bound (used after swap-in).
     * Shifts PCB bounds, program counter, and the cached instruction/variable offsets.
     */
    public void relocate(int newLowerBound) {
        int oldLowerBound = pcb.getLowerBound();
        int shift = newLowerBound - oldLowerBound;
        if (shift == 0) return;

        pcb.setLowerBound(newLowerBound);
        pcb.setUpperBound(pcb.getUpperBound() + shift);
        pcb.setProgramCounter(pcb.getProgramCounter() + shift);

        instructionStart += shift;
        variableStart += shift;

        // Re-write PCB words to ensure bounds/PC are consistent at the new location.
        int pid = pcb.getProcessId();
        memory.write(newLowerBound,     "PCB_PID_" + pid,    pid);
        memory.write(newLowerBound + 1, "PCB_STATE_" + pid,  pcb.getState().toString());
        memory.write(newLowerBound + 2, "PCB_PC_" + pid,     pcb.getProgramCounter());
        memory.write(newLowerBound + 3, "PCB_BOUNDS_" + pid, newLowerBound + "-" + pcb.getUpperBound());
    }

    public PCB getPcb() { return pcb; }
    public int getInstructionStart() { return instructionStart; }
    public int getInstructionCount() { return instructionCount; }
    public int getVariableStart() { return variableStart; }
    public int getArrivalTime() { return arrivalTime; }
    public int getBurstTime() { return burstTime; }
    public int getWaitingTime() { return waitingTime; }
    public void incrementWaitingTime() { this.waitingTime++; }
    public boolean isSwappedOut() { return swappedOut; }
    public void setSwappedOut(boolean v) { this.swappedOut = v; }
    public Memory getMemory() { return memory; }

    public int getPid() { return pcb.getProcessId(); }

    @Override
    public String toString() {
        return "Process{PID=" + getPid() + ", State=" + pcb.getState() +
               ", PC=" + pcb.getProgramCounter() + ", Arrival=" + arrivalTime + "}";
    }
}
