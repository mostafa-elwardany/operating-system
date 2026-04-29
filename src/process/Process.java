package process;

import memory.Memory;
import memory.MemoryWord;
import memory.PCB;

public class Process {
    private PCB pcb;
    private Memory memory;
    private int instructionStart;
    private int instructionCount;
    private int variableStart;
    private String programPath;
    private int arrivalTime;
    private int finishTime;
    private int burstTime;
    private int waitingTime;
    private boolean swappedOut;

    
    public static final int PCB_SIZE = 4;
    public static final int VAR_SIZE = 3;

    public Process(int pid, String programPath, String[] instructions, Memory memory,
                   int lowerBound, int arrivalTime) {
        this.memory = memory;
        this.programPath = programPath;
        this.arrivalTime = arrivalTime;
        this.finishTime = -1;
        this.burstTime = instructions.length;
        this.waitingTime = 0;
        this.swappedOut = false;

        
        int pcbStart = lowerBound;
        this.instructionStart = lowerBound + PCB_SIZE;
        this.instructionCount = instructions.length;
        this.variableStart = instructionStart + instructionCount;

        int upperBound = lowerBound + PCB_SIZE + instructionCount + VAR_SIZE - 1;
        this.pcb = new PCB(pid, lowerBound, upperBound);
        this.pcb.setProgramCounter(instructionStart);

        
        memory.write(pcbStart,     "PCB_PID_"    + pid, pid);
        memory.write(pcbStart + 1, "PCB_STATE_"  + pid, ProcessState.READY.toString());
        memory.write(pcbStart + 2, "PCB_PC_"     + pid, instructionStart);
        memory.write(pcbStart + 3, "PCB_BOUNDS_" + pid, lowerBound + "-" + upperBound);

        
        for (int i = 0; i < instructions.length; i++) {
            memory.write(instructionStart + i, "INSTR_" + pid + "_" + i, instructions[i]);
        }

        
        for (int i = 0; i < VAR_SIZE; i++) {
            memory.write(variableStart + i, "VAR_" + pid + "_SLOT_" + i, null);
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
            System.err.println("[WARN] PID=" + getPid() + " is swapped out; cannot set variable.");
            return;
        }
        String slotKey = "VAR_" + pcb.getProcessId() + "_name_" + name;

        
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            if (slotKey.equals(w.getKey())) {
                memory.write(i, slotKey, value);
                return;
            }
        }
        
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            if (w.getValue() == null) {
                memory.write(i, slotKey, value);
                return;
            }
        }
        System.err.println("[WARN] No free variable slot for PID=" + pcb.getProcessId()
                + " var=" + name + " (all 3 slots used)");
    }

    public Object getVariable(String name) {
        if (swappedOut) return null;
        String slotKey = "VAR_" + pcb.getProcessId() + "_name_" + name;
        for (int i = variableStart; i < variableStart + VAR_SIZE; i++) {
            MemoryWord w = memory.read(i);
            if (slotKey.equals(w.getKey())) {
                return w.getValue();
            }
        }
        return null;
    }

    public void syncStateToMemory() {
        if (swappedOut) return;
        memory.write(pcb.getLowerBound() + 1,
                "PCB_STATE_" + pcb.getProcessId(), pcb.getState().toString());
    }

    public void syncPCToMemory() {
        if (swappedOut) return;
        memory.write(pcb.getLowerBound() + 2,
                "PCB_PC_" + pcb.getProcessId(), pcb.getProgramCounter());
    }

    

    public void relocate(int newLowerBound) {
        int oldLowerBound = pcb.getLowerBound();
        int shift = newLowerBound - oldLowerBound;
        if (shift == 0) return;

        pcb.setLowerBound(newLowerBound);
        pcb.setUpperBound(pcb.getUpperBound() + shift);
        pcb.setProgramCounter(pcb.getProgramCounter() + shift);

        instructionStart += shift;
        variableStart += shift;

        int pid = pcb.getProcessId();
        memory.write(newLowerBound,     "PCB_PID_"    + pid, pid);
        memory.write(newLowerBound + 1, "PCB_STATE_"  + pid, pcb.getState().toString());
        memory.write(newLowerBound + 2, "PCB_PC_"     + pid, pcb.getProgramCounter());
        memory.write(newLowerBound + 3, "PCB_BOUNDS_" + pid, newLowerBound + "-" + pcb.getUpperBound());
    }

    public PCB getPcb() { return pcb; }
    public int getInstructionStart() { return instructionStart; }
    public int getInstructionCount() { return instructionCount; }
    public int getVariableStart() { return variableStart; }
    public String getProgramPath() { return programPath; }
    public String getProgramName() {
        if (programPath == null) return "(unknown)";
        int slash = Math.max(programPath.lastIndexOf('/'), programPath.lastIndexOf('\\'));
        return (slash >= 0 && slash + 1 < programPath.length())
                ? programPath.substring(slash + 1) : programPath;
    }
    public int getArrivalTime() { return arrivalTime; }
    public int getFinishTime() { return finishTime; }
    public void setFinishTime(int finishTime) { this.finishTime = finishTime; }
    public int getBurstTime() { return burstTime; }
    public int getRemainingBurstTime() {
        int executed = pcb.getProgramCounter() - instructionStart;
        return Math.max(0, instructionCount - executed);
    }
    public int getWaitingTime() { return waitingTime; }
    public void incrementWaitingTime() { this.waitingTime++; }
    public boolean isSwappedOut() { return swappedOut; }
    public void setSwappedOut(boolean v) { this.swappedOut = v; }
    public Memory getMemory() { return memory; }
    public int getPid() { return pcb.getProcessId(); }

    @Override
    public String toString() {
        return "Process{" + getProgramName() + ", PID=" + getPid()
                + ", State=" + pcb.getState() + ", PC=" + pcb.getProgramCounter()
                + ", Arrival=" + arrivalTime + ", Finish=" + finishTime + "}";
    }
}
