package ivan.zelezinski.ascii;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AsciiGlyphRasterizer {

	static final String FONT_RESOURCE = "/fonts/IBMPlexMono-Regular.ttf";
	static final String BRAILLE_FONT_RESOURCE = "/fonts/CascadiaMono-Regular.ttf";
	static final double CELL_WIDTH_EM = 0.6;
	static final double BRAILLE_CELL_WIDTH_EM = 1200.0 / 2048.0;
	static final double LINE_HEIGHT_EM = 1.05;

	private final Font plexFont;
	private final Font cascadiaFont;
	private final int glyphSizePx;

	public AsciiGlyphRasterizer(@Value("${ascii.export.glyph-size-px:12}") int glyphSizePx) {
		this.glyphSizePx = glyphSizePx;
		this.plexFont = loadFont(FONT_RESOURCE, "IBM Plex Mono", glyphSizePx);
		this.cascadiaFont = loadFont(BRAILLE_FONT_RESOURCE, "Cascadia Mono", glyphSizePx);
	}

	public BufferedImage render(ConvertResponse sheet, Background background, ConvertOptions options) {
		String[] lines = sheet.ascii().split("\n", -1);
		int columns = sheet.width();
		int rows = sheet.height();
		boolean braille = options.usesBrailleAspect();
		double cellWidthEm = braille ? BRAILLE_CELL_WIDTH_EM : CELL_WIDTH_EM;
		int width = Math.max(1, (int) Math.round(columns * glyphSizePx * cellWidthEm));
		int height = Math.max(1, (int) Math.round(rows * glyphSizePx * LINE_HEIGHT_EM));
		if (width > AsciiConverter.MAX_SOURCE_SIDE
				|| height > AsciiConverter.MAX_SOURCE_SIDE
				|| (long) width * height > AsciiConverter.MAX_SOURCE_PIXELS) {
			throw new ImageTooLargeException();
		}
		return draw(lines, columns, rows, width, height, background, braille);
	}

	private BufferedImage draw(
			String[] lines,
			int columns,
			int rows,
			int width,
			int height,
			Background background,
			boolean braille) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			graphics.setColor(paper(background));
			graphics.fillRect(0, 0, width, height);
			graphics.setFont(braille ? cascadiaFont : plexFont);
			graphics.setColor(ink(background));
			FontMetrics metrics = graphics.getFontMetrics();
			double cellW = (double) width / Math.max(1, columns);
			double cellH = (double) height / Math.max(1, rows);
			int baseline = metrics.getAscent();
			for (int row = 0; row < rows; row++) {
				String line = row < lines.length ? lines[row] : "";
				float y = (float) (row * cellH + baseline);
				for (int column = 0; column < columns; column++) {
					char glyph = column < line.length() ? line.charAt(column) : ' ';
					if (glyph == ' ') {
						continue;
					}
					graphics.drawString(String.valueOf(glyph), (float) (column * cellW), y);
				}
			}
		} finally {
			graphics.dispose();
		}
		return image;
	}

	private static Font loadFont(String resource, String family, int glyphSizePx) {
		try (InputStream input = AsciiGlyphRasterizer.class.getResourceAsStream(resource)) {
			if (input == null) {
				throw new IllegalStateException(family + " font resource is missing");
			}
			Font created = Font.createFont(Font.TRUETYPE_FONT, input);
			GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(created);
			return created.deriveFont(Font.PLAIN, (float) glyphSizePx);
		} catch (FontFormatException | IOException ex) {
			throw new IllegalStateException(family + " font could not be loaded", ex);
		}
	}

	private static Color paper(Background background) {
		return switch (background) {
			case DARK -> new Color(0, 0, 0);
			case LIGHT -> new Color(0xf5, 0xf5, 0xf5);
		};
	}

	private static Color ink(Background background) {
		return switch (background) {
			case DARK -> new Color(0xf5, 0xf5, 0xf5);
			case LIGHT -> new Color(0x0a, 0x0a, 0x0a);
		};
	}

}
