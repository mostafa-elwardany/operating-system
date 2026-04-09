
public class PCB {
	int ID;
	String state; //can be enum
	int pc;
	int[] boundry;
	boolean inMemory;
	int arrivalTime;
	   public PCB(int id, int arrivalTime) {
	        this.ID = id;
	        this.state = "Ready";
	        this.pc = -1; 
	        this.inMemory = false;
	        this.arrivalTime = arrivalTime;
	    }
	
	public void setState(String val){
		state = val;
	}
	
	public void setBounds(int lower,int higher){
		boundry[0] = lower;
		boundry[1] = higher;
	}
}
