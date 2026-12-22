package ivan.zelezinski.ascii;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.springframework.stereotype.Service;

@Service
public class ConvertPipeline {

	private final AsciiConverter asciiConverter;
	private final SvgRasterizer svgRasterizer;

	public ConvertPipeline(AsciiConverter asciiConverter, SvgRasterizer svgRasterizer) {
		this.asciiConverter = asciiConverter;
		this.svgRasterizer = svgRasterizer;
	}

	public ConvertResponse convert(ConvertJobRequest request) throws IOException {
		if (ImageFormat.isSvg(request.bytes())) {
			return asciiConverter.convertRaster(
					svgRasterizer.rasterize(request.bytes()),
					request.width(),
					request.height(),
					request.background(),
					request.options());
		}
		return asciiConverter.convert(
				new ByteArrayInputStream(request.bytes()),
				request.width(),
				request.height(),
				request.background(),
				request.options());
	}

}
