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
	static final double CELL_WIDTH_EM = 0.6;
	static final double LINE_HEIGHT_EM = 1.05;

	private final Font font;
	private final int glyphSizePx;
	private final int cellWidth;
	private final int cellHeight;

	public AsciiGlyphRasterizer(@Value("${ascii.export.glyph-size-px:12}") int glyphSizePx) {
		this.glyphSizePx = glyphSizePx;
		this.font = loadFont(glyphSizePx);
		this.cellWidth = Math.max(1, Math.round(glyphSizePx * 0.6f));
		this.cellHeight = Math.max(1, Math.round(glyphSizePx * 1.05f));
	}

	public BufferedImage rasterize(String ascii, Background background) {
		String[] lines = ascii.split("\n", -1);
		int columns = 0;
		for (String line : lines) {
			columns = Math.max(columns, line.length());
		}
		int rows = Math.max(1, lines.length);
		int width = even(Math.max(2, columns * cellWidth));
		int height = even(Math.max(2, rows * cellHeight));
		return draw(lines, columns, rows, width, height, background, true);
	}

	public BufferedImage render(ConvertResponse sheet, Background background) {
		String[] lines = sheet.ascii().split("\n", -1);
		int columns = sheet.width();
		int rows = sheet.height();
		int width = Math.max(1, (int) Math.round(columns * glyphSizePx * CELL_WIDTH_EM));
		int height = Math.max(1, (int) Math.round(rows * glyphSizePx * LINE_HEIGHT_EM));
		if (width > AsciiConverter.MAX_SOURCE_SIDE
				|| height > AsciiConverter.MAX_SOURCE_SIDE
				|| (long) width * height > AsciiConverter.MAX_SOURCE_PIXELS) {
			throw new ImageTooLargeException();
		}
		return draw(lines, columns, rows, width, height, background, false);
	}

	int cellWidth() {
		return cellWidth;
	}

	int cellHeight() {
		return cellHeight;
	}

	private BufferedImage draw(
			String[] lines,
			int columns,
			int rows,
			int width,
			int height,
			Background background,
			boolean evenCells) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			graphics.setColor(paper(background));
			graphics.fillRect(0, 0, width, height);
			graphics.setFont(font);
			graphics.setColor(ink(background));
			FontMetrics metrics = graphics.getFontMetrics();
			double cellW = evenCells ? cellWidth : (double) width / Math.max(1, columns);
			double cellH = evenCells ? cellHeight : (double) height / Math.max(1, rows);
			int baseline = evenCells
					? Math.max(metrics.getAscent(), (cellHeight + metrics.getAscent() - metrics.getDescent()) / 2)
					: metrics.getAscent();
			for (int row = 0; row < rows; row++) {
				String line = row < lines.length ? lines[row] : "";
				float y = evenCells ? row * cellHeight + baseline : (float) (row * cellH + baseline);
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

	private static Font loadFont(int glyphSizePx) {
		try (InputStream input = AsciiGlyphRasterizer.class.getResourceAsStream(FONT_RESOURCE)) {
			if (input == null) {
				throw new IllegalStateException("IBM Plex Mono font resource is missing");
			}
			Font created = Font.createFont(Font.TRUETYPE_FONT, input);
			GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(created);
			return created.deriveFont(Font.PLAIN, (float) glyphSizePx);
		} catch (FontFormatException | IOException ex) {
			throw new IllegalStateException("IBM Plex Mono font could not be loaded", ex);
		}
	}

	private static int even(int value) {
		return (value & 1) == 0 ? value : value + 1;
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
