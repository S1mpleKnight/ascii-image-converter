package ivan.zelezinski.ascii;

public class ConvertQueueFullException extends RuntimeException {

	public ConvertQueueFullException() {
		super("queue-full");
	}

}
