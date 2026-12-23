package ivan.zelezinski.ascii;

import java.io.IOException;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ConvertRequestParser {

	static final long MAX_IMAGE_BYTES = 50L * 1024 * 1024;

	public ConvertJobRequest parse(
			MultipartFile file,
			Integer width,
			Integer height,
			String background,
			String ramp,
			String algorithm) {
		int resolvedWidth = Optional.ofNullable(width).orElse(100);
		if (resolvedWidth < 20 || resolvedWidth > 400) {
			throw new InvalidConvertRequestException("invalid-width");
		}
		Optional<Integer> requestedHeight = Optional.ofNullable(height);
		requestedHeight.ifPresent(ConvertRequestParser::requireHeightInRange);
		Background parsedBackground = parseBackground(Optional.ofNullable(background).orElse("dark"));
		Ramp parsedRamp = parseRamp(Optional.ofNullable(ramp).orElse("short"));
		ConvertOptions options = parseOptions(parsedRamp, algorithm);
		if (file.getSize() > MAX_IMAGE_BYTES) {
			throw new ImageUploadTooLargeException();
		}
		try {
			byte[] bytes = file.getBytes();
			if (bytes.length == 0) {
				throw new InvalidConvertRequestException("missing-image");
			}
			if (bytes.length > MAX_IMAGE_BYTES) {
				throw new ImageUploadTooLargeException();
			}
			if (ImageFormat.isHeicOrAvif(bytes) && !HeifNative.available()) {
				throw new UnsupportedImageException("heic-avif-decoder");
			}
			if (!ImageFormat.isSvg(bytes) && !ImageFormat.isSupported(bytes)) {
				throw new UnsupportedImageException("unsupported-image");
			}
			String fileName = Optional.ofNullable(file.getOriginalFilename()).orElse("");
			return new ConvertJobRequest(bytes, resolvedWidth, requestedHeight, parsedBackground, options, fileName);
		} catch (IOException ex) {
			throw new UnreadableImageException(ex);
		}
	}

	private static void requireHeightInRange(int height) {
		if (height < 1 || height > AsciiConverter.MAX_ASCII_HEIGHT) {
			throw new InvalidConvertRequestException("invalid-height");
		}
	}

	private static Background parseBackground(String background) {
		if ("dark".equals(background)) {
			return Background.DARK;
		}
		if ("light".equals(background)) {
			return Background.LIGHT;
		}
		throw new InvalidConvertRequestException("invalid-background");
	}

	static ConvertOptions parseOptions(Ramp ramp, String algorithm) {
		if (algorithm == null || algorithm.isBlank()) {
			return ConvertOptions.legacy(ramp);
		}
		return new ConvertOptions(parseAlgorithm(algorithm), ramp, true);
	}

	private static Algorithm parseAlgorithm(String algorithm) {
		return switch (algorithm) {
			case "brightness" -> Algorithm.BRIGHTNESS;
			case "braille" -> Algorithm.BRAILLE;
			default -> throw new InvalidConvertRequestException("invalid-algorithm");
		};
	}

	private static Ramp parseRamp(String ramp) {
		if ("short".equals(ramp)) {
			return Ramp.SHORT;
		}
		if ("long".equals(ramp)) {
			return Ramp.LONG;
		}
		throw new InvalidConvertRequestException("invalid-ramp");
	}

}
