package main;

import interpreter.Interpreter;
import memory.Memory;
import process.Process;
import process.ProcessManager;
import process.ProcessState;
import scheduler.MLFQScheduler;
import scheduler.RoundRobinScheduler;
import scheduler.Scheduler;

public class Clock {
    private int currentTime;
    private Scheduler scheduler;
    private ProcessManager processManager;
    private Interpreter interpreter;
    private Memory memory;
    private Process runningProcess;
    private boolean running;
    private Runnable onTick; // GUI callback

    // For RR / MLFQ instruction counting
    private int instructionsThisTick;

    public Clock(Scheduler scheduler, ProcessManager processManager,
                 Interpreter interpreter, Memory memory) {
        this.scheduler = scheduler;
        this.processManager = processManager;
        this.interpreter = interpreter;
        this.memory = memory;
        this.currentTime = 0;
        this.running = false;
        this.runningProcess = null;
        this.instructionsThisTick = 0;
    }

    public void setOnTick(Runnable callback) {
        this.onTick = callback;
    }

    public void tick() {
        System.out.println("\n========== CLOCK TICK: " + currentTime + " ==========");

        // 1. Check process arrivals
        processManager.checkArrivals(currentTime);

        // 2. Select next process to run
        if (runningProcess == null || runningProcess.getPcb().getState() != ProcessState.RUNNING) {
            runningProcess = scheduler.selectNext();
            if (runningProcess != null) {
                if (runningProcess.isSwappedOut()) {
                    processManager.swapIn(runningProcess);
                }
                runningProcess.getPcb().setState(ProcessState.RUNNING);
                runningProcess.syncStateToMemory();
                instructionsThisTick = 0;
                System.out.println("[SCHEDULER] Dispatched PID=" + runningProcess.getPid()
                        + " | Algorithm: " + scheduler.getClass().getSimpleName());
                printQueues();
            }
        }

        // 4. Execute instructions
        if (runningProcess != null) {
            int maxInstructions = getMaxInstructions();
            boolean blocked = false;

            while (instructionsThisTick < maxInstructions && runningProcess.hasMoreInstructions()) {
                boolean wasBlocked = interpreter.executeInstruction(runningProcess);
                instructionsThisTick++;

                if (scheduler instanceof RoundRobinScheduler) {
                    ((RoundRobinScheduler) scheduler).instructionExecuted();
                } else if (scheduler instanceof MLFQScheduler) {
                    ((MLFQScheduler) scheduler).instructionExecuted(runningProcess);
                }

                if (wasBlocked) {
                    blocked = true;
                    break;
                }
            }

            // 5. Check if finished
            if (!runningProcess.hasMoreInstructions() && !blocked) {
                System.out.println("[FINISHED] PID=" + runningProcess.getPid() + " completed at time " + currentTime);
                runningProcess.getPcb().setState(ProcessState.FINISHED);
                runningProcess.syncStateToMemory();
                scheduler.removeFromReady(runningProcess);
                printQueues();
                runningProcess = null;
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).clearCurrent();
            } else if (blocked) {
                runningProcess = null;
            } else if (instructionsThisTick >= maxInstructions) {
                // Time slice expired for RR
                System.out.println("[SCHEDULER] Time slice expired for PID=" + runningProcess.getPid());
                runningProcess.getPcb().setState(ProcessState.READY);
                runningProcess.syncStateToMemory();
                printQueues();
                runningProcess = null;
            }
        }

        // 6. Tick waiting times
        scheduler.tickWaitingTimes(runningProcess);

        // 7. Print memory
        memory.printMemory();

        // 8. Notify GUI
        if (onTick != null) onTick.run();

        currentTime++;
    }

    private int getMaxInstructions() {
        if (scheduler instanceof RoundRobinScheduler) {
            return ((RoundRobinScheduler) scheduler).getQuantum();
        }
        if (scheduler instanceof MLFQScheduler) {
            return ((MLFQScheduler) scheduler).getCurrentQuantum();
        }
        return Integer.MAX_VALUE; // HRRN runs to completion per scheduling decision
    }

    public void run() {
        running = true;
        while (running && hasWork()) {
            tick();
        }
        System.out.println("\n[OS] All processes finished. Simulation complete.");
    }

    public boolean hasWork() {
         return processManager.hasFutureArrivals(currentTime) ||
             !scheduler.getReadyQueue().isEmpty() ||
             !scheduler.getBlockedQueue().isEmpty() ||
             runningProcess != null;
    }

    public void stepOnce() { tick(); }
    public void stop() { running = false; }
    public int getCurrentTime() { return currentTime; }
    public Process getRunningProcess() { return runningProcess; }

    private void printQueues() {
        System.out.println("[QUEUES]");
        scheduler.printQueues();
        if (scheduler instanceof MLFQScheduler) {
            ((MLFQScheduler) scheduler).printMLFQState();
        }
    }
}
