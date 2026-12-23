package ivan.zelezinski.ascii;

public interface ConvertJobQueue {

	void enqueue(String jobId);

	boolean hasCapacity();

}
