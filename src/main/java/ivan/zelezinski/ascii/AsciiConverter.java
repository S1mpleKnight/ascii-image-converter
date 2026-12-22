package ivan.zelezinski.ascii;

import com.twelvemonkeys.contrib.exif.EXIFUtilities;
import com.twelvemonkeys.contrib.tiff.TIFFUtilities;
import com.twelvemonkeys.image.ResampleOp;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;

@Service
public class AsciiConverter {

	// IBM Plex Mono advance is 600/1000 em; the preview line box is 1.05.
	static final double CELL_ASPECT = 0.6 / 1.05;
	// Cascadia Mono advance is 1200/2048 em; the preview line box stays 1.05.
	static final double BRAILLE_CELL_ASPECT = (1200.0 / 2048.0) / 1.05;
	static final int MAX_SOURCE_SIDE = 8192;
	static final int MAX_SOURCE_PIXELS = 16_777_216;
	static final int MAX_ASCII_HEIGHT = 400;

	private final AsciiStrategies strategies;

	public AsciiConverter(AsciiStrategies strategies) {
		this.strategies = strategies;
	}

	public ConvertResponse convert(
			InputStream imageStream,
			int width,
			Optional<Integer> height,
			Background background,
			ConvertOptions options) throws IOException {
		byte[] imageBytes = PngTextChunks.stripIfPng(imageStream.readAllBytes());
		ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(imageBytes));
		if (input == null) {
			throw new IOException("Image could not be read");
		}
		try (input) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				throw new IOException("Image could not be read");
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, false);
				int sourceWidth = reader.getWidth(0);
				int sourceHeight = reader.getHeight(0);
				if (isOversized(sourceWidth, sourceHeight)) {
					throw new ImageTooLargeException();
				}
				BufferedImage source = reader.read(0);
				if (source == null) {
					throw new IOException("Image could not be read");
				}
				if (isOversized(source.getWidth(), source.getHeight())) {
					throw new ImageTooLargeException();
				}
				source = applyStoredOrientation(source, reader.getImageMetadata(0));
				return convertRaster(source, width, height, background, options);
			} finally {
				reader.dispose();
			}
		}
	}

	public ConvertResponse convertRaster(
			BufferedImage source,
			int width,
			Optional<Integer> height,
			Background background,
			ConvertOptions options) {
		if (source == null) {
			throw new UnreadableImageException(new IOException("Image could not be read"));
		}
		if (isOversized(source.getWidth(), source.getHeight())) {
			throw new ImageTooLargeException();
		}
		double aspect = options.usesBrailleAspect() ? BRAILLE_CELL_ASPECT : CELL_ASPECT;
		int proportionalHeight = Math.max(
				1,
				(int) Math.round(width * (double) source.getHeight() / source.getWidth() * aspect));
		int automaticHeight = Math.min(MAX_ASCII_HEIGHT, proportionalHeight);
		int gridHeight = height
				.map(requested -> resolveRequestedHeight(requested, automaticHeight))
				.orElse(automaticHeight);
		AsciiStrategy strategy = strategies.strategy(options);
		SampleSize sample = strategy.sampleSize(width, gridHeight);
		BufferedImage scaled = scale(source, sample.width(), sample.height());
		BufferedImage grid = compositeOnBackground(scaled, background);
		String ascii = strategy.render(grid, background, options.ramp());
		return new ConvertResponse(ascii, width, gridHeight);
	}

	private static BufferedImage applyStoredOrientation(BufferedImage source, IIOMetadata metadata) {
		int orientation = EXIFUtilities.findImageOrientation(metadata).value();
		return TIFFUtilities.applyOrientation(source, orientation);
	}

	private static int resolveRequestedHeight(int requested, int automaticHeight) {
		if (requested < automaticHeight || requested > MAX_ASCII_HEIGHT) {
			throw new InvalidConvertRequestException("invalid-height");
		}
		return requested;
	}

	private static boolean isOversized(int sourceWidth, int sourceHeight) {
		return sourceWidth > MAX_SOURCE_SIDE
				|| sourceHeight > MAX_SOURCE_SIDE
				|| (long) sourceWidth * sourceHeight > MAX_SOURCE_PIXELS;
	}

	private static BufferedImage scale(BufferedImage source, int width, int height) {
		return new ResampleOp(width, height, ResampleOp.FILTER_LANCZOS).filter(source, null);
	}

	private static BufferedImage compositeOnBackground(BufferedImage scaled, Background background) {
		BufferedImage grid = new BufferedImage(
				scaled.getWidth(), scaled.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = grid.createGraphics();
		try {
			graphics.setColor(matte(background));
			graphics.fillRect(0, 0, grid.getWidth(), grid.getHeight());
			graphics.setComposite(AlphaComposite.SrcOver);
			graphics.drawImage(scaled, 0, 0, null);
		} finally {
			graphics.dispose();
		}
		return grid;
	}

	private static Color matte(Background background) {
		return switch (background) {
			case DARK -> new Color(0, 0, 0);
			case LIGHT -> new Color(0xf5, 0xf5, 0xf5);
		};
	}

}
