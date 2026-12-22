package ivan.zelezinski.ascii;

public class UnreadableVideoException extends RuntimeException {

	public UnreadableVideoException() {
		super("unreadable-video");
	}

	public UnreadableVideoException(Throwable cause) {
		super("unreadable-video", cause);
	}

}
