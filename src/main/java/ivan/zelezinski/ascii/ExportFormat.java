package ivan.zelezinski.ascii;

import java.util.Locale;
import java.util.Optional;

public enum ExportFormat {
	JPEG("jpeg", "jpg", "image/jpeg", "jpeg"),
	PNG("png", "png", "image/png", "png"),
	GIF("gif", "gif", "image/gif", "gif"),
	BMP("bmp", "bmp", "image/bmp", "bmp"),
	TIFF("tiff", "tiff", "image/tiff", "tiff"),
	WEBP("webp", "webp", "image/webp", "webp");

	private final String parameter;
	private final String extension;
	private final String mediaType;
	private final String imageIoName;

	ExportFormat(String parameter, String extension, String mediaType, String imageIoName) {
		this.parameter = parameter;
		this.extension = extension;
		this.mediaType = mediaType;
		this.imageIoName = imageIoName;
	}

	public String parameter() {
		return parameter;
	}

	public String extension() {
		return extension;
	}

	public String mediaType() {
		return mediaType;
	}

	public String imageIoName() {
		return imageIoName;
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

	public static ExportFormat fromUpload(byte[] bytes) {
		return ImageFormat.detect(bytes).orElse(PNG);
	}

}
