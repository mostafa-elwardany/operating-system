import java.util.LinkedList;
import java.util.Queue;


public class Mutex {
	Queue<PCB> blocked;
	String name;
	int mutex;
	PCB owner;
	
	public Mutex(String name){
		this.name = name;
		owner = null;
		mutex = -1;
		blocked = new LinkedList<>();
	}
	public boolean semWait(PCB p){
		mutex--;
		if(mutex<0){
			blocked.add(p);
			return false;
		}
		else{
			owner = p;
			return true;
		}
	}
	
	public void semSignal(PCB p){//might need more
		if(p==owner){
			mutex++;
			owner = null;
			return;
		}
		if(mutex<=0){
			PCB next = blocked.poll();
			owner = next;
		}
	}
}
