package ivan.zelezinski.ascii;

public record ConvertExportSource(
		String ascii,
		int width,
		int height,
		String background,
		String algorithm,
		String fileName) {
}
