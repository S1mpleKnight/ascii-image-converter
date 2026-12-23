package ivan.zelezinski.ascii;

import java.util.Locale;
import java.util.Optional;

public enum ExportFormat {
	JPEG("jpeg", "jpg"),
	PNG("png", "png"),
	GIF("gif", "gif"),
	BMP("bmp", "bmp"),
	TIFF("tiff", "tiff"),
	WEBP("webp", "webp");

	private final String parameter;
	private final String extension;

	ExportFormat(String parameter, String extension) {
		this.parameter = parameter;
		this.extension = extension;
	}

	public String parameter() {
		return parameter;
	}

	public String extension() {
		return extension;
	}

	public static ExportFormat parse(String value) {
		String normalized = Optional.ofNullable(value).orElse("").strip().toLowerCase(Locale.ROOT);
		if ("jpg".equals(normalized)) {
			return JPEG;
		}
		if ("tif".equals(normalized)) {
			return TIFF;
		}
		for (ExportFormat format : values()) {
			if (format.parameter.equals(normalized)) {
				return format;
			}
		}
		throw new InvalidConvertRequestException("invalid-format");
	}

}
