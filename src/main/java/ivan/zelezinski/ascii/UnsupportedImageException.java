package ivan.zelezinski.ascii;

public class UnsupportedImageException extends RuntimeException {

	private final String code;

	public UnsupportedImageException(String code) {
		super(code);
		this.code = code;
	}

	public String getCode() {
		return code;
	}

}
