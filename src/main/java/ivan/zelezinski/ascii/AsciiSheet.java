package ivan.zelezinski.ascii;

final class AsciiSheet {

	private AsciiSheet() {
	}

	static String fromIndices(int[][] indices, String characters) {
		StringBuilder ascii = new StringBuilder();
		for (int y = 0; y < indices.length; y++) {
			if (y > 0) {
				ascii.append('\n');
			}
			for (int x = 0; x < indices[y].length; x++) {
				ascii.append(characters.charAt(indices[y][x]));
			}
		}
		return ascii.toString();
	}
}
