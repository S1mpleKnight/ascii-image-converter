package ivan.zelezinski.ascii;

public record ExportJobMessage(
		String exportJobId,
		String ascii,
		int width,
		int height,
		String background,
		String algorithm,
		String format,
		String fileName,
		String accessToken) {
}
