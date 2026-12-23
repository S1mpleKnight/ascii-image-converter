package ivan.zelezinski.ascii;

import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ConvertController {

	private final ConvertRequestParser parser;
	private final ConvertJobService convertJobService;

	public ConvertController(ConvertRequestParser parser, ConvertJobService convertJobService) {
		this.parser = parser;
		this.convertJobService = convertJobService;
	}

	@PostMapping(path = "/api/convert", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ConvertResponse convert(
			@RequestParam("file") MultipartFile file,
			@RequestParam(name = "width", required = false) Integer width,
			@RequestParam(name = "height", required = false) Integer height,
			@RequestParam(name = "background", required = false) String background,
			@RequestParam(name = "ramp", required = false) String ramp,
			@RequestParam(name = "algorithm", required = false) String algorithm) {
		try {
			return convertJobService.convertNow(parser.parse(file, width, height, background, ramp, algorithm));
		} catch (IOException ex) {
			throw new UnreadableImageException(ex);
		}
	}

}
