package ivan.zelezinski.ascii;

public class InvalidConvertRequestException extends RuntimeException {

	private final String code;

	public InvalidConvertRequestException(String code) {
		super(code);
		this.code = code;
	}

	public String getCode() {
		return code;
	}

}
