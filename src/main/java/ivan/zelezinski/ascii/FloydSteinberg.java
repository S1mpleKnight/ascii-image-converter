package ivan.zelezinski.ascii;

final class FloydSteinberg {

	private FloydSteinberg() {
	}

	static int[][] indices(double[][] tone, int rampLength) {
		int height = tone.length;
		int width = tone[0].length;
		double[][] buffer = copy(tone, height, width);
		int[][] indices = new int[height][width];
		int steps = rampLength - 1;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				double value = Math.clamp(buffer[y][x], 0.0, 255.0);
				int index = (int) Math.round(value / 255.0 * steps);
				if (index < 0) {
					index = 0;
				} else if (index > steps) {
					index = steps;
				}
				double level = index * 255.0 / steps;
				double error = value - level;
				indices[y][x] = index;
				add(buffer, height, width, y, x + 1, error * (7.0 / 16.0));
				add(buffer, height, width, y + 1, x - 1, error * (3.0 / 16.0));
				add(buffer, height, width, y + 1, x, error * (5.0 / 16.0));
				add(buffer, height, width, y + 1, x + 1, error * (1.0 / 16.0));
			}
		}
		return indices;
	}

	private static double[][] copy(double[][] tone, int height, int width) {
		double[][] buffer = new double[height][width];
		for (int y = 0; y < height; y++) {
			System.arraycopy(tone[y], 0, buffer[y], 0, width);
		}
		return buffer;
	}

	private static void add(double[][] buffer, int height, int width, int y, int x, double amount) {
		if (y < 0 || y >= height || x < 0 || x >= width) {
			return;
		}
		buffer[y][x] += amount;
	}

}
