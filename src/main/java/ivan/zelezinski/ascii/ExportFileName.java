package ivan.zelezinski.ascii;

public final class ExportFileName {

	private ExportFileName() {
	}

	public static String of(String uploadedName, String extension) {
		String leaf = leafName(uploadedName);
		int dot = leaf.lastIndexOf('.');
		String stem = withoutIllegalFileChars(dot > 0 ? leaf.substring(0, dot) : leaf).replaceAll("[ .]+$", "");
		if (stem.isEmpty()) {
			return "ascii." + extension;
		}
		return stem + "-ascii." + extension;
	}

	private static String leafName(String uploadedName) {
		String name = uploadedName;
		if (name == null) {
			name = "";
		}
		int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
		return slash >= 0 ? name.substring(slash + 1) : name;
	}

	private static String withoutIllegalFileChars(String value) {
		StringBuilder cleaned = new StringBuilder();
		for (int i = 0; i < value.length(); i++) {
			char character = value.charAt(i);
			if (character <= 31 || character == 127 || "\\/:*?\"<>|".indexOf(character) >= 0) {
				continue;
			}
			cleaned.append(character);
		}
		return cleaned.toString();
	}

}
