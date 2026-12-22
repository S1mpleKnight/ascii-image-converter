package ivan.zelezinski.ascii;

public record VideoProbe(
		String formatName,
		double durationSeconds,
		double frameRate,
		int width,
		int height,
		int frameCount) {
}
