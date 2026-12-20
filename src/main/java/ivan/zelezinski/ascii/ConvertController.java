package ivan.zelezinski.ascii;

import java.io.ByteArrayInputStream;
import java.io.IOException;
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
			@RequestParam("width") int width,
			@RequestParam("background") String background) {
		if (width < 20 || width > 200) {
			throw new InvalidConvertRequestException("invalid-width");
		}
		Background parsedBackground = parseBackground(background);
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
			return asciiConverter.convert(new ByteArrayInputStream(bytes), width, parsedBackground);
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
