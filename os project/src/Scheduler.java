import java.util.Queue;


public class Scheduler {
	public Queue<PCB> ready;
	public Queue<PCB> block;
	public PCB runningprocess;
	
	public void RR() {
		
	}
    public void HRRN() {
    	
    }
    public void MLFQ() {
    	
    }
    
    public void blockProcess(PCB p) {
        ready.remove(p);
        block.add(p);
        p.setState("Blocked");
    }
}


