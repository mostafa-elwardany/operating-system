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

    // How many instructions to execute per clock tick (time unit)
    private int instructionsPerTick = 1;

    // For RR / MLFQ instruction counting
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
        this.instructionsThisTick = 0;
    }

    public void setOnTick(Runnable callback) {
        this.onTick = callback;
    }

    public void setInstructionsPerTick(int instructionsPerTick) {
        this.instructionsPerTick = Math.max(1, instructionsPerTick);
    }

    public int getInstructionsPerTick() {
        return instructionsPerTick;
    }

    public void tick() {
        System.out.println("\n========== CLOCK TICK: " + currentTime + " ==========");

        // Instructions executed in THIS clock tick (time unit)
        instructionsThisTick = 0;

        // 1. Check process arrivals
        processManager.checkArrivals(currentTime);

        // 2. Select next process to run
        if (runningProcess == null || runningProcess.getPcb().getState() != ProcessState.RUNNING) {
            runningProcess = scheduler.selectNext();
            if (runningProcess != null) {
                if (runningProcess.isSwappedOut()) {
                    boolean ok = processManager.swapIn(runningProcess);
                    if (!ok || runningProcess.isSwappedOut()) {
                        System.err.println("[SWAP IN] Failed for PID=" + runningProcess.getPid() + " — skipping this tick.");
                        runningProcess = null;
                        // Continue the tick without executing a process.
                    }
                }
                runningProcess.getPcb().setState(ProcessState.RUNNING);
                remainingQuantum = getMaxInstructions();
                runningProcess.syncStateToMemory();
                String sliceInfo;
                if (scheduler instanceof RoundRobinScheduler) {
                    sliceInfo = "quantum=" + ((RoundRobinScheduler) scheduler).getQuantum() + " instr";
                } else if (scheduler instanceof MLFQScheduler) {
                    sliceInfo = "Q" + ((MLFQScheduler) scheduler).getCurrentLevel() +
                            " quantum=" + ((MLFQScheduler) scheduler).getCurrentQuantum() + " instr";
                } else {
                    sliceInfo = "1 instr/tick";
                }

                System.out.println("[SCHEDULER] Dispatched PID=" + runningProcess.getPid()
                        + " | Algorithm: " + scheduler.getClass().getSimpleName()
                        + " | " + sliceInfo);
                printQueues();
            }
        }

        // 4. Execute instructions
        if (runningProcess != null) {
            boolean blocked = false;
            Process executedThisTick = runningProcess;

            int maxToExecuteThisTick = Math.max(1, instructionsPerTick);
            for (int i = 0; i < maxToExecuteThisTick; i++) {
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
                scheduler.removeFromBlocked(runningProcess);
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).onProcessFinished(runningProcess);
                if (scheduler instanceof MLFQScheduler)
                    ((MLFQScheduler) scheduler).clearCurrent();

                processManager.terminate(runningProcess);
                printQueues();
                runningProcess = null;
            } else if (blocked) {
                if (scheduler instanceof RoundRobinScheduler)
                    ((RoundRobinScheduler) scheduler).onProcessBlocked(runningProcess);
                if (scheduler instanceof MLFQScheduler)
                    ((MLFQScheduler) scheduler).clearCurrent();
                printQueues();
                runningProcess = null;
            } else if (remainingQuantum <= 0) {
                // Time slice/quantum expired (preemptive schedulers)
                if (scheduler instanceof RoundRobinScheduler || scheduler instanceof MLFQScheduler) {
                    System.out.println("[SCHEDULER] Time slice expired for PID=" + runningProcess.getPid());
                    runningProcess.getPcb().setState(ProcessState.READY);
                    runningProcess.syncStateToMemory();
                    if (scheduler instanceof RoundRobinScheduler)
                        ((RoundRobinScheduler) scheduler).onTimeSliceExpired(runningProcess);
                    printQueues();
                    runningProcess = null;
                }
            }

            // 6. Tick waiting times (exclude the process that executed this tick)
            scheduler.tickWaitingTimes(executedThisTick);
        } else {
            // 6. Tick waiting times (no running process)
            scheduler.tickWaitingTimes(null);
        }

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
        // Non-preemptive schedulers: no time-slice budget (bounded by instructionsPerTick)
        return Integer.MAX_VALUE;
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
