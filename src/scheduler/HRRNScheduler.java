package scheduler;

import process.Process;
import process.ProcessState;

public class HRRNScheduler extends Scheduler {

    @Override
    public Process selectNext() {
        if (readyQueue.isEmpty()) return null;

        Process best = null;
        double bestRatio = -1;

        for (Process p : readyQueue) {
            if (p.getPcb().getState() == ProcessState.BLOCKED) continue;
            int wt = p.getWaitingTime();
            int bt = p.getRemainingBurstTime();
            if (bt == 0) continue;
            double ratio = (double)(wt + bt) / bt;
            if (ratio > bestRatio) {
                bestRatio = ratio;
                best = p;
            }
        }
        return best;
    }
}
