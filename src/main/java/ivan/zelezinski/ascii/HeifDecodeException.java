package ivan.zelezinski.ascii;

import java.io.IOException;

final class HeifDecodeException extends IOException {

	HeifDecodeException(String message) {
		super(message);
	}

	HeifDecodeException(String message, Throwable cause) {
		super(message, cause);
	}

}
