package ivan.zelezinski.ascii;

public class ImageUploadTooLargeException extends RuntimeException {

	public ImageUploadTooLargeException() {
		super("file-too-large");
	}

}
