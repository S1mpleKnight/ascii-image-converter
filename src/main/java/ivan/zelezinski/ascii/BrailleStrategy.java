package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import org.springframework.stereotype.Component;

@Component
public class BrailleStrategy implements AsciiStrategy {

	private static final int THRESHOLD = 128;
	private static final int[] BIT_X = {0, 0, 0, 1, 1, 1, 0, 1};
	private static final int[] BIT_Y = {0, 1, 2, 0, 1, 2, 3, 3};

	@Override
	public SampleSize sampleSize(int width, int height) {
		return new SampleSize(width * 2, height * 4);
	}

	@Override
	public String render(BufferedImage grid, Background background, Ramp ramp) {
		int columns = grid.getWidth() / 2;
		int rows = grid.getHeight() / 4;
		StringBuilder ascii = new StringBuilder();
		for (int row = 0; row < rows; row++) {
			if (row > 0) {
				ascii.append('\n');
			}
			for (int column = 0; column < columns; column++) {
				ascii.append(cell(grid, background, column, row));
			}
		}
		return ascii.toString();
	}

	private static char cell(BufferedImage grid, Background background, int column, int row) {
		int mask = 0;
		for (int bit = 0; bit < 8; bit++) {
			int x = column * 2 + BIT_X[bit];
			int y = row * 4 + BIT_Y[bit];
			if (ToneGrid.tone(grid.getRGB(x, y), background) >= THRESHOLD) {
				mask |= 1 << bit;
			}
		}
		return (char) (0x2800 + mask);
	}
}
