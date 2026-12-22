package ivan.zelezinski.ascii;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ConvertController {

	private final AsciiConverter asciiConverter;

	public ConvertController(AsciiConverter asciiConverter) {
		this.asciiConverter = asciiConverter;
	}

	@PostMapping(path = "/api/convert", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ConvertResponse convert(
			@RequestParam("file") MultipartFile file,
			@RequestParam(name = "width", required = false) Integer width,
			@RequestParam(name = "height", required = false) Integer height,
			@RequestParam(name = "background", required = false) String background,
			@RequestParam(name = "ramp", required = false) String ramp) {
		int resolvedWidth = Optional.ofNullable(width).orElse(100);
		if (resolvedWidth < 20 || resolvedWidth > 400) {
			throw new InvalidConvertRequestException("invalid-width");
		}
		Optional<Integer> requestedHeight = Optional.ofNullable(height);
		requestedHeight.ifPresent(ConvertController::requireHeightInRange);
		Background parsedBackground = parseBackground(Optional.ofNullable(background).orElse("dark"));
		Ramp parsedRamp = parseRamp(Optional.ofNullable(ramp).orElse("short"));
		try {
			byte[] bytes = file.getBytes();
			if (bytes.length == 0) {
				throw new InvalidConvertRequestException("missing-image");
			}
			if (ImageFormat.isHeicOrAvif(bytes)) {
				throw new UnsupportedImageException("heic-avif");
			}
			if (ImageFormat.isSvg(bytes)) {
				throw new UnsupportedImageException("svg");
			}
			if (!ImageFormat.isSupported(bytes)) {
				throw new UnsupportedImageException("unsupported-image");
			}
			return asciiConverter.convert(
					new ByteArrayInputStream(bytes),
					resolvedWidth,
					requestedHeight,
					parsedBackground,
					parsedRamp);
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
