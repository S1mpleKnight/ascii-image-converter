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
	static final int MAX_SOURCE_SIDE = 8192;
	static final int MAX_SOURCE_PIXELS = 16_777_216;
	static final int MAX_ASCII_HEIGHT = 400;

	public ConvertResponse convert(
			InputStream imageStream,
			int width,
			Optional<Integer> height,
			Background background,
			Ramp ramp) throws IOException {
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
				return convertRaster(source, width, height, background, ramp);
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
			Ramp ramp) {
		if (source == null) {
			throw new UnreadableImageException(new IOException("Image could not be read"));
		}
		if (isOversized(source.getWidth(), source.getHeight())) {
			throw new ImageTooLargeException();
		}
		int proportionalHeight = Math.max(
				1,
				(int) Math.round(width * (double) source.getHeight() / source.getWidth() * CELL_ASPECT));
		int automaticHeight = Math.min(MAX_ASCII_HEIGHT, proportionalHeight);
		int gridHeight = height
				.map(requested -> resolveRequestedHeight(requested, automaticHeight))
				.orElse(automaticHeight);
		BufferedImage scaled = scale(source, width, gridHeight);
		BufferedImage grid = compositeOnBackground(scaled, background);
		String ascii = toAscii(grid, background, ramp);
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

	private static String toAscii(BufferedImage grid, Background background, Ramp ramp) {
		String characters = AsciiRamps.characters(ramp);
		if (ramp == Ramp.LONG) {
			return quantize(grid, background, characters);
		}
		int width = grid.getWidth();
		int height = grid.getHeight();
		double[][] tone = new double[height][width];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				tone[y][x] = tone(grid.getRGB(x, y), background);
			}
		}
		int[][] indices = FloydSteinberg.indices(tone, characters.length());
		StringBuilder ascii = new StringBuilder();
		for (int y = 0; y < height; y++) {
			if (y > 0) {
				ascii.append('\n');
			}
			for (int x = 0; x < width; x++) {
				ascii.append(characters.charAt(indices[y][x]));
			}
		}
		return ascii.toString();
	}

	private static String quantize(BufferedImage grid, Background background, String characters) {
		StringBuilder ascii = new StringBuilder();
		for (int y = 0; y < grid.getHeight(); y++) {
			if (y > 0) {
				ascii.append('\n');
			}
			for (int x = 0; x < grid.getWidth(); x++) {
				double tone = tone(grid.getRGB(x, y), background);
				int index = (int) Math.round(tone / 255.0 * (characters.length() - 1));
				ascii.append(characters.charAt(index));
			}
		}
		return ascii.toString();
	}

	private static double tone(int rgb, Background background) {
		int red = (rgb >> 16) & 0xff;
		int green = (rgb >> 8) & 0xff;
		int blue = rgb & 0xff;
		double luma = 0.299 * red + 0.587 * green + 0.114 * blue;
		return background == Background.DARK ? luma : 255.0 - luma;
	}

}
