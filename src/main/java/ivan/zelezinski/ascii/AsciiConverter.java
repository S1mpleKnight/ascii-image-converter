package ivan.zelezinski.ascii;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;

@Service
public class AsciiConverter {

	static final String RAMP = " .:-=+*#%@";
	static final double CELL_ASPECT = 0.5;

	public ConvertResponse convert(InputStream imageStream, int width, Background background) throws IOException {
		BufferedImage source = ImageIO.read(imageStream);
		if (source == null) {
			throw new IOException("Image could not be read");
		}

		int height = Math.max(1, (int) Math.round(width * (double) source.getHeight() / source.getWidth() * CELL_ASPECT));
		BufferedImage grid = scale(source, width, height);
		String ascii = toAscii(grid, background);
		return new ConvertResponse(ascii, width, height);
	}

	private static BufferedImage scale(BufferedImage source, int width, int height) {
		BufferedImage grid = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = grid.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		graphics.drawImage(source, 0, 0, width, height, null);
		graphics.dispose();
		return grid;
	}

	private static String toAscii(BufferedImage grid, Background background) {
		StringBuilder ascii = new StringBuilder();
		for (int y = 0; y < grid.getHeight(); y++) {
			if (y > 0) {
				ascii.append('\n');
			}
			for (int x = 0; x < grid.getWidth(); x++) {
				int rgb = grid.getRGB(x, y);
				int red = (rgb >> 16) & 0xff;
				int green = (rgb >> 8) & 0xff;
				int blue = rgb & 0xff;
				double luma = 0.299 * red + 0.587 * green + 0.114 * blue;
				double tone = background == Background.DARK ? luma : 255.0 - luma;
				int index = (int) Math.round(tone / 255.0 * (RAMP.length() - 1));
				ascii.append(RAMP.charAt(index));
			}
		}
		return ascii.toString();
	}

}
