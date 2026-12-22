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
public class ExportController {

	private final ConvertRequestParser parser;
	private final AsciiExporter asciiExporter;

	public ExportController(ConvertRequestParser parser, AsciiExporter asciiExporter) {
		this.parser = parser;
		this.asciiExporter = asciiExporter;
	}

	@PostMapping(path = "/api/export", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<byte[]> export(
			@RequestParam("file") MultipartFile file,
			@RequestParam(name = "width", required = false) Integer width,
			@RequestParam(name = "height", required = false) Integer height,
			@RequestParam(name = "background", required = false) String background,
			@RequestParam(name = "ramp", required = false) String ramp,
			@RequestParam(name = "format", required = false) String format,
			@RequestParam(name = "algorithm", required = false) String algorithm) {
		ConvertJobRequest request = parser.parse(file, width, height, background, ramp, algorithm);
		Optional<ExportFormat> requestedFormat = Optional.ofNullable(format)
				.filter(value -> !value.isBlank())
				.map(ExportFormat::parse);
		ExportResult result = asciiExporter.export(
				request,
				requestedFormat,
				Optional.ofNullable(file.getOriginalFilename()).orElse(""));
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(result.fileName())
				.build();
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.contentType(MediaType.parseMediaType(result.contentType()))
				.body(result.bytes());
	}
}
