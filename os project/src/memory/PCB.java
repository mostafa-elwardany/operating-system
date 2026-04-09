package memory;

import process.ProcessState;

public class PCB {
    private int processId;
    private ProcessState state;
    private int programCounter;
    private int lowerBound;
    private int upperBound;

    public PCB(int processId, int lowerBound, int upperBound) {
        this.processId = processId;
        this.state = ProcessState.READY;
        this.programCounter = lowerBound;
        this.lowerBound = lowerBound;
        this.upperBound = upperBound;
    }

    public int getProcessId() { return processId; }
    public ProcessState getState() { return state; }
    public void setState(ProcessState state) { this.state = state; }
    public int getProgramCounter() { return programCounter; }
    public void setProgramCounter(int pc) { this.programCounter = pc; }
    public void incrementPC() { this.programCounter++; }
    public int getLowerBound() { return lowerBound; }
    public int getUpperBound() { return upperBound; }

    public void setLowerBound(int lowerBound) { this.lowerBound = lowerBound; }
    public void setUpperBound(int upperBound) { this.upperBound = upperBound; }

    @Override
    public String toString() {
        return String.format("PCB{PID=%d, State=%s, PC=%d, Bounds=[%d-%d]}",
                processId, state, programCounter, lowerBound, upperBound);
    }
}
