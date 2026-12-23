package ivan.zelezinski.ascii;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;

public final class JobAccessTokens {

	public static final String HEADER = "X-Job-Access-Token";

	private static final SecureRandom RANDOM = new SecureRandom();

	private JobAccessTokens() {
	}

	public static String create() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	public static boolean matches(String expected, String provided) {
		if (expected == null) {
			return false;
		}
		String actual = Optional.ofNullable(provided).orElse("");
		return MessageDigest.isEqual(sha256(expected), sha256(actual));
	}

	private static byte[] sha256(String value) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
