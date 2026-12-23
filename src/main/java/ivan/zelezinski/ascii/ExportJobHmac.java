package ivan.zelezinski.ascii;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class ExportJobHmac {

	public static final String HEADER = "ascii-export-hmac";

	private static final String ALGORITHM = "HmacSHA256";
	private static final int MIN_SECRET_LENGTH = 32;

	private final byte[] secret;

	public ExportJobHmac(@Value("${ascii.export.hmac-secret:}") String secret) {
		String value = Optional.ofNullable(secret).orElse("");
		this.secret = value.getBytes(StandardCharsets.UTF_8);
	}

	public String sign(String payload) {
		if (secret.length < MIN_SECRET_LENGTH) {
			throw new IllegalStateException("Export HMAC secret is not configured");
		}
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(new SecretKeySpec(secret, ALGORITHM));
			byte[] digest = mac.doFinal(Optional.ofNullable(payload).orElse("").getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (Exception ex) {
			throw new IllegalStateException("Export HMAC could not be computed", ex);
		}
	}

}
