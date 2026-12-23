package ivan.zelezinski.ascii;

import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ConvertJobController {

	private final ConvertRequestParser parser;
	private final ConvertJobService convertJobService;

	public ConvertJobController(ConvertRequestParser parser, ConvertJobService convertJobService) {
		this.parser = parser;
		this.convertJobService = convertJobService;
	}

	@PostMapping(path = "/api/convert/jobs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ConvertJobAccepted> submit(
			@RequestParam("file") MultipartFile file,
			@RequestParam(name = "width", required = false) Integer width,
			@RequestParam(name = "height", required = false) Integer height,
			@RequestParam(name = "background", required = false) String background,
			@RequestParam(name = "ramp", required = false) String ramp,
			@RequestParam(name = "algorithm", required = false) String algorithm) {
		ConvertJobAccepted accepted = convertJobService.submit(
				parser.parse(file, width, height, background, ramp, algorithm));
		return ResponseEntity.accepted()
				.location(URI.create("/api/convert/jobs/" + accepted.jobId()))
				.body(accepted);
	}

	@GetMapping("/api/convert/jobs/{jobId}")
	public ConvertJobView status(
			@PathVariable String jobId,
			@RequestHeader(name = JobAccessTokens.HEADER, required = false) String accessToken,
			WebRequest request) {
		return convertJobService.view(jobId, accessToken, request.getLocale());
	}

}
