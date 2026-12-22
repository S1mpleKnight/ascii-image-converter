package ivan.zelezinski.ascii;

public class FfmpegUnavailableException extends RuntimeException {

	public FfmpegUnavailableException() {
		super("ffmpeg-unavailable");
	}

	public FfmpegUnavailableException(Throwable cause) {
		super("ffmpeg-unavailable", cause);
	}

}
