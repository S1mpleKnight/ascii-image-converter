package ivan.zelezinski.ascii;

import java.util.Optional;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ConvertVideoController {

	private final VideoConverter videoConverter;

	public ConvertVideoController(VideoConverter videoConverter) {
		this.videoConverter = videoConverter;
	}

	@PostMapping(path = "/api/convert-video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<byte[]> convertVideo(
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
		requestedHeight.ifPresent(ConvertVideoController::requireHeightInRange);
		Background parsedBackground = parseBackground(Optional.ofNullable(background).orElse("dark"));
		Ramp parsedRamp = parseRamp(Optional.ofNullable(ramp).orElse("short"));
		if (file.getSize() > VideoConverter.MAX_VIDEO_BYTES) {
			throw new VideoUploadTooLargeException();
		}
		byte[] body = videoConverter.convert(file, resolvedWidth, requestedHeight, parsedBackground, parsedRamp);
		String filename = downloadName(Optional.ofNullable(file.getOriginalFilename()).orElse(""));
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType("video/mp4"))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(filename)
						.build()
						.toString())
				.body(body);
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

	static String downloadName(String uploadedName) {
		String leaf = uploadedName.replace('\\', '/');
		int slash = leaf.lastIndexOf('/');
		if (slash >= 0) {
			leaf = leaf.substring(slash + 1);
		}
		int dot = leaf.lastIndexOf('.');
		String stem = (dot > 0 ? leaf.substring(0, dot) : leaf).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "").strip();
		if (stem.isEmpty()) {
			return "ascii.mp4";
		}
		return stem + "-ascii.mp4";
	}

}
