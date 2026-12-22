package ivan.zelezinski.ascii;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Component;

@Component
public class RasterImageWriter {

	static final float JPEG_QUALITY = 0.92f;

	private final WebpEncoder webpEncoder;

	public RasterImageWriter(WebpEncoder webpEncoder) {
		this.webpEncoder = webpEncoder;
	}

	public byte[] write(BufferedImage image, ExportFormat format) {
		if (format == ExportFormat.WEBP) {
			return webpEncoder.encode(image);
		}
		BufferedImage source = format == ExportFormat.GIF ? indexed(image) : image;
		Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(format.imageIoName());
		if (!writers.hasNext()) {
			throw new IllegalStateException("No ImageIO writer for " + format.parameter());
		}
		ImageWriter writer = writers.next();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
			writer.setOutput(stream);
			ImageWriteParam param = writer.getDefaultWriteParam();
			if (format == ExportFormat.JPEG && param.canWriteCompressed()) {
				param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
				param.setCompressionQuality(JPEG_QUALITY);
			}
			writer.write(null, new IIOImage(source, null, null), param);
		} catch (IOException ex) {
			throw new IllegalStateException("Image could not be written as " + format.parameter(), ex);
		} finally {
			writer.dispose();
		}
		return output.toByteArray();
	}

	private static BufferedImage indexed(BufferedImage source) {
		BufferedImage indexed = new BufferedImage(
				source.getWidth(), source.getHeight(), BufferedImage.TYPE_BYTE_INDEXED);
		Graphics2D graphics = indexed.createGraphics();
		try {
			graphics.drawImage(source, 0, 0, null);
		} finally {
			graphics.dispose();
		}
		return indexed;
	}
}
