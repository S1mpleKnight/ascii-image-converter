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
			@RequestParam(name = "background", required = false) String background) {
		int resolvedWidth = Optional.ofNullable(width).orElse(100);
		if (resolvedWidth < 20 || resolvedWidth > 200) {
			throw new InvalidConvertRequestException("invalid-width");
		}
		Background parsedBackground = parseBackground(Optional.ofNullable(background).orElse("dark"));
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
			return asciiConverter.convert(new ByteArrayInputStream(bytes), resolvedWidth, parsedBackground);
		} catch (IOException ex) {
			throw new UnreadableImageException(ex);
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

}
