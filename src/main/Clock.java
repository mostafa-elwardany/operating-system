package main;

import interpreter.Interpreter;
import memory.Memory;
import process.Process;
import process.ProcessManager;
import process.ProcessState;
import scheduler.MLFQScheduler;
import scheduler.RoundRobinScheduler;
import scheduler.Scheduler;

import java.util.Comparator;
import java.util.function.Consumer;

public class Clock {
    private int currentTime;
    private Scheduler scheduler;
    private ProcessManager processManager;
    private Interpreter interpreter;
    private Memory memory;
    private Process runningProcess;
    private boolean running;
    private Runnable onTick;
    private Consumer<Process> onProcessFinished;
    private boolean completionSummaryPrinted = false;

    private int instructionsPerTick = 1;
    private int instructionsThisTick;
    private int remainingQuantum = 0;

    public Clock(Scheduler scheduler, ProcessManager processManager,
                 Interpreter interpreter, Memory memory) {
        this.scheduler = scheduler;
        this.processManager = processManager;
        this.interpreter = interpreter;
        this.memory = memory;
        this.currentTime = 0;
        this.running = false;
        this.runningProcess = null;
    }

    public void setOnTick(Runnable callback) { this.onTick = callback; }
    public void setInstructionsPerTick(int n) { this.instructionsPerTick = Math.max(1, n); }
    public int getInstructionsPerTick() { return instructionsPerTick; }

    public void tick() {
        System.out.println("\n==== Clock Tick: " + currentTime + " ====");

        instructionsThisTick = 0;

        
        processManager.checkArrivals(currentTime);

        
        boolean isNonPreemptive = !(scheduler instanceof RoundRobinScheduler)
                && !(scheduler instanceof MLFQScheduler);

        if (isNonPreemptive
                && runningProcess != null
                && runningProcess.getPcb().getState() == ProcessState.RUNNING
                && runningProcess.hasMoreInstructions()) {
            
        } else if (runningProcess == null
                || runningProcess.getPcb().getState() != ProcessState.RUNNING) {
            runningProcess = scheduler.selectNext();
            if (runningProcess != null) {
                
                if (runningProcess.isSwappedOut()) {
                    System.out.println("[Swap In] Bringing PID=" + runningProcess.getPid() + " back from disk...");
                    boolean ok = processManager.swapIn(runningProcess);
                    if (!ok || runningProcess.isSwappedOut()) {
                        System.err.println("[Swap In] FAILED for PID=" + runningProcess.getPid() + " - skipping tick.");
                        runningProcess = null;
                    }
                }

                if (runningProcess != null) {
                    runningProcess.getPcb().setState(ProcessState.RUNNING);
                    remainingQuantum = getMaxInstructions();
                    runningProcess.syncStateToMemory();

                    
                    String sliceInfo;
                    if (scheduler instanceof RoundRobinScheduler) {
                        sliceInfo = "RR | quantum=" + ((RoundRobinScheduler) scheduler).getQuantum() + " instr";
                    } else if (scheduler instanceof MLFQScheduler) {
                        MLFQScheduler mlfq = (MLFQScheduler) scheduler;
                        sliceInfo = "MLFQ | Q" + mlfq.getCurrentLevel()
                                + " quantum=" + mlfq.getCurrentQuantum() + " instr";
                    } else {
                        sliceInfo = "HRRN | non-preemptive";
                    }
                    System.out.println("[Running] PID=" + runningProcess.getPid()
                            + " (" + runningProcess.getProgramName() + ")"
                            + " | " + sliceInfo);
                    printQueues();
                }
            }
        }

        
        if (runningProcess == null) {
            System.out.println("[CPU] Idle - no process ready.");
        }

        
        if (runningProcess != null) {
            boolean blocked = false;
            Process executedThisTick = runningProcess;
            int maxToExecute = Math.max(1, instructionsPerTick);

            for (int i = 0; i < maxToExecute; i++) {
                if (runningProcess == null) break;
                if (!runningProcess.hasMoreInstructions()) break;
                if (remainingQuantum <= 0) break;

                boolean wasBlocked = interpreter.executeInstruction(runningProcess);
                instructionsThisTick++;
                remainingQuantum--;

                if (scheduler instanceof RoundRobinScheduler) {
                    ((RoundRobinScheduler) scheduler).instructionExecuted();
                } else if (scheduler instanceof MLFQScheduler) {
                    ((MLFQScheduler) scheduler).instructionExecuted(runningProcess);
                    if (((MLFQScheduler) scheduler).isCurrentNull()) break;
                }

                if (wasBlocked) {
                    blocked = true;
                    break;
                }
            }

            
            if (runningProcess != null && !runningProcess.hasMoreInstructions() && !blocked) {
                
                System.out.println("[Done] PID=" + runningProcess.getPid()
                        + " (" + runningProcess.getProgramName() + ")"
                        + " completed at time " + currentTime);
                runningProcess.setFinishTime(currentTime);
                runningProcess.getPcb().setState(ProcessState.FINISHED);
                runningProcess.syncStateToMemory();
                scheduler.removeFromReady(runningProcess);
                scheduler.removeFromBlocked(runningProcess);
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).onProcessFinished(runningProcess);
                if (scheduler instanceof MLFQScheduler)
                    ((MLFQScheduler) scheduler).clearCurrent();
                processManager.terminate(runningProcess);
                if (onProcessFinished != null) onProcessFinished.accept(runningProcess);
                printQueues();
                runningProcess = null;

            } else if (blocked) {
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).onProcessBlocked(runningProcess);
                if (scheduler instanceof MLFQScheduler)
                    ((MLFQScheduler) scheduler).clearCurrent();
                printQueues();
                runningProcess = null;

            } else if (remainingQuantum <= 0
                    && (scheduler instanceof RoundRobinScheduler
                        || scheduler instanceof MLFQScheduler)) {
                
                System.out.println("[Scheduler] Time slice expired for PID=" + runningProcess.getPid());
                runningProcess.getPcb().setState(ProcessState.READY);
                runningProcess.syncStateToMemory();
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).onTimeSliceExpired(runningProcess);
                printQueues();
                runningProcess = null;
            }

            
            scheduler.tickWaitingTimes(executedThisTick);
        } else {
            scheduler.tickWaitingTimes(null);
        }

        
        memory.printMemory();

        
        if (onTick != null) onTick.run();

        currentTime++;

        if (!completionSummaryPrinted && !hasWork()) {
            completionSummaryPrinted = true;
            printArrivalCompletionSummary();
        }
    }

    private void printArrivalCompletionSummary() {
        System.out.println("\n========== Simulation Complete ==========");
        System.out.println("[Summary] Process arrival & completion times:");
        java.util.List<Process> procs = new java.util.ArrayList<>(processManager.getAllProcesses());
        procs.sort(Comparator.comparingInt(Process::getArrivalTime)
                             .thenComparingInt(Process::getPid));
        for (Process p : procs) {
            int finish = p.getFinishTime();
            String finishStr = (finish >= 0) ? ("t=" + finish) : "(not finished)";
            System.out.println("  PID=" + p.getPid() + " " + p.getProgramName()
                    + " | arrived t=" + p.getArrivalTime()
                    + " | finished " + finishStr
                    + " | waiting=" + p.getWaitingTime());
        }
        System.out.println("=========================================");
    }

    private int getMaxInstructions() {
        if (scheduler instanceof RoundRobinScheduler)
            return ((RoundRobinScheduler) scheduler).getQuantum();
        if (scheduler instanceof MLFQScheduler)
            return ((MLFQScheduler) scheduler).getCurrentQuantum();
        return Integer.MAX_VALUE;
    }

    public void run() {
        running = true;
        while (running && hasWork()) tick();
        System.out.println("\n[OS] All processes finished. Simulation complete.");
        if (!completionSummaryPrinted) {
            completionSummaryPrinted = true;
            printArrivalCompletionSummary();
        }
    }

    public boolean hasWork() {
        boolean rrPending = (scheduler instanceof RoundRobinScheduler)
                && ((RoundRobinScheduler) scheduler).hasPendingRequeue();
        return processManager.hasFutureArrivals(currentTime)
                || !scheduler.getReadyQueue().isEmpty()
                || !scheduler.getBlockedQueue().isEmpty()
                || rrPending
                || runningProcess != null;
    }

    private void printQueues() {
        System.out.println("[Queues]");
        scheduler.printQueues();
        if (scheduler instanceof MLFQScheduler)
            ((MLFQScheduler) scheduler).printMLFQState();
    }

    public void stepOnce() { tick(); }
    public void stop() { running = false; }
    public int getCurrentTime() { return currentTime; }
    public Process getRunningProcess() { return runningProcess; }
    public void setOnProcessFinished(Consumer<Process> callback) { this.onProcessFinished = callback; }
}
