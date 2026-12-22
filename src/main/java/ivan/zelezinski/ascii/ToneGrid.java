package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;

final class ToneGrid {

	private ToneGrid() {
	}

	static double[][] from(BufferedImage grid, Background background) {
		int width = grid.getWidth();
		int height = grid.getHeight();
		double[][] tone = new double[height][width];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				tone[y][x] = tone(grid.getRGB(x, y), background);
			}
		}
		return tone;
	}

	static double tone(int rgb, Background background) {
		int red = (rgb >> 16) & 0xff;
		int green = (rgb >> 8) & 0xff;
		int blue = rgb & 0xff;
		double luma = 0.299 * red + 0.587 * green + 0.114 * blue;
		return background == Background.DARK ? luma : 255.0 - luma;
	}
}
