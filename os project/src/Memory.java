import java.util.LinkedList;
import java.util.Queue;
public class Memory {
	Object[] memory = new Object[40];//first 4 are for pcb, then 3 for variables then X for the instructions
	int current= 0;
	boolean[] bitmap = new boolean[40];//to track the gaps
	public Queue<PCB> inmemory = new LinkedList<>();
	public void write(int address, Object data) {
	    if (address >= 0 && address < 40) {
	        memory[address] = data; //
	    } else {
	        System.out.println("memory out of bounds");
	    }
	}
	
	public Object read(int address){
		if(address>=0&&address<40)
		return memory[address];
		else{
			System.out.print("memory violation");
			return null;
		}
	}
	public int allocate(int size){
		int start = -1;
		int temp = 0;
		for(int i = 0;i<40;i++){
			if(bitmap[i]==false&&start==-1){
				start = i;
				temp++;
			}
			else if(bitmap[i]==false){
				temp++;
			}
			else if(bitmap[i] && temp<size){
				start = -1;
				temp = 0;
			}
			else if(temp==size){
				updatebitmap(start,size,true);
				return start;
			}
		}
		return -1;
	}
	public void updatebitmap(int start,int size,boolean status){
		for(int i = start;size>0;size--){
			bitmap[i]=status;
		}
		return;
	}
	
	public void unload(PCB p){//probably needs more than this
		int start = p.boundry[0];
		int end = p.boundry[1];
		int size = end - start;
		inmemory.remove(p);
		updatebitmap(start,size,false);
	}
	
	
}
