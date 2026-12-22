package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class AsciiExporter {

	private final ConvertPipeline pipeline;
	private final AsciiGlyphRasterizer renderer;
	private final RasterImageWriter writer;

	public AsciiExporter(ConvertPipeline pipeline, AsciiGlyphRasterizer renderer, RasterImageWriter writer) {
		this.pipeline = pipeline;
		this.renderer = renderer;
		this.writer = writer;
	}

	public ExportResult export(ConvertJobRequest request, Optional<ExportFormat> requestedFormat, String uploadedName) {
		try {
			ConvertResponse sheet = pipeline.convert(request);
			ExportFormat format = requestedFormat.orElseGet(() -> ExportFormat.fromUpload(request.bytes()));
			BufferedImage raster = renderer.render(sheet, request.background(), request.options());
			byte[] bytes = writer.write(raster, format);
			return new ExportResult(bytes, format.mediaType(), ExportFileName.of(uploadedName, format.extension()));
		} catch (IOException ex) {
			throw new UnreadableImageException(ex);
		}
	}
}
