package ivan.zelezinski.ascii;

import java.net.URI;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

@RestController
public class ExportJobController {

	private final ExportJobService exportJobService;

	public ExportJobController(ExportJobService exportJobService) {
		this.exportJobService = exportJobService;
	}

	@PostMapping(path = "/api/export/jobs", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ExportJobAccepted> submit(
			@RequestBody ExportJobSubmitRequest request,
			@RequestHeader(name = JobAccessTokens.HEADER, required = false) String accessToken) {
		ExportJobAccepted accepted = exportJobService.submit(request, accessToken);
		return ResponseEntity.accepted()
				.location(URI.create("/api/export/jobs/" + accepted.exportJobId()))
				.body(accepted);
	}

	@GetMapping("/api/export/jobs/{exportJobId}")
	public ExportJobView status(
			@PathVariable String exportJobId,
			@RequestHeader(name = JobAccessTokens.HEADER, required = false) String accessToken,
			WebRequest request) {
		return exportJobService.view(exportJobId, accessToken, request.getLocale());
	}

	@GetMapping("/api/export/jobs/{exportJobId}/file")
	public ResponseEntity<byte[]> file(
			@PathVariable String exportJobId,
			@RequestHeader(name = JobAccessTokens.HEADER, required = false) String accessToken,
			WebRequest request) {
		ExportJobFile file = exportJobService.file(exportJobId, accessToken, request.getLocale());
		ContentDisposition disposition = ContentDisposition.attachment()
				.filename(file.fileName())
				.build();
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.contentType(MediaType.parseMediaType(file.contentType()))
				.body(file.bytes());
	}

}
