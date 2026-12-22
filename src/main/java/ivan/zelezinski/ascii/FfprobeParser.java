package ivan.zelezinski.ascii;

import java.util.Locale;

final class FfprobeParser {

	private FfprobeParser() {
	}

	static VideoProbe parse(String output) {
		String formatName = "";
		double duration = Double.NaN;
		double frameRate = Double.NaN;
		int width = 0;
		int height = 0;
		int frameCount = 0;
		for (String rawLine : output.split("\\R")) {
			String line = rawLine.trim();
			int split = line.indexOf('=');
			if (split <= 0) {
				continue;
			}
			String key = line.substring(0, split).trim().toLowerCase(Locale.ROOT);
			String value = line.substring(split + 1).trim();
			if (value.isEmpty() || "n/a".equalsIgnoreCase(value)) {
				continue;
			}
			switch (key) {
				case "format_name" -> formatName = value;
				case "duration" -> duration = parseDuration(duration, value);
				case "avg_frame_rate", "r_frame_rate" -> frameRate = parseRate(frameRate, value);
				case "width" -> width = parsePositiveInt(width, value);
				case "height" -> height = parsePositiveInt(height, value);
				case "nb_frames" -> frameCount = parsePositiveInt(frameCount, value);
				default -> {
				}
			}
		}
		if (formatName.isBlank() || width <= 0 || height <= 0) {
			throw new UnreadableVideoException();
		}
		if (Double.isNaN(frameRate) || frameRate <= 0) {
			frameRate = 25.0;
		}
		if (Double.isNaN(duration) || duration < 0) {
			duration = frameCount > 0 ? frameCount / frameRate : 0;
		}
		return new VideoProbe(formatName, duration, frameRate, width, height, frameCount);
	}

	static boolean formatAllowed(String formatName) {
		String normalized = formatName.toLowerCase(Locale.ROOT);
		return normalized.contains("mp4")
				|| normalized.contains("mov")
				|| normalized.contains("matroska")
				|| normalized.contains("webm")
				|| normalized.contains("3gp");
	}

	private static double parseDuration(double current, String value) {
		if (!Double.isNaN(current) && current > 0) {
			return current;
		}
		try {
			return Double.parseDouble(value);
		} catch (NumberFormatException ex) {
			return current;
		}
	}

	private static double parseRate(double current, String value) {
		if (!Double.isNaN(current) && current > 0) {
			return current;
		}
		try {
			int slash = value.indexOf('/');
			if (slash < 0) {
				return Double.parseDouble(value);
			}
			double numerator = Double.parseDouble(value.substring(0, slash));
			double denominator = Double.parseDouble(value.substring(slash + 1));
			if (denominator == 0) {
				return current;
			}
			return numerator / denominator;
		} catch (NumberFormatException ex) {
			return current;
		}
	}

	private static int parsePositiveInt(int current, String value) {
		if (current > 0) {
			return current;
		}
		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException ex) {
			return current;
		}
	}

}
