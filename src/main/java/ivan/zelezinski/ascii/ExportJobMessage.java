package ivan.zelezinski.ascii;

import java.time.Instant;

public record ExportJobMessage(
		String exportJobId,
		String ascii,
		int width,
		int height,
		String background,
		String algorithm,
		String format,
		String fileName,
		Instant createdAt,
		String accessToken) {
}
