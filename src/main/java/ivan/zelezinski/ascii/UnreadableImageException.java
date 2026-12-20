package ivan.zelezinski.ascii;

public class UnreadableImageException extends RuntimeException {

	public UnreadableImageException(Throwable cause) {
		super("unreadable-image", cause);
	}

}
