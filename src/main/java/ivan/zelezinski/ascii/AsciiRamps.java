package ivan.zelezinski.ascii;

final class AsciiRamps {

	static final String SHORT = " .:-=+*#%@";

	static final String LONG =
			" .'`^\",:;Il!i><~+_-?][}{1)(|\\/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$";

	private AsciiRamps() {
	}

	static String characters(Ramp ramp) {
		return switch (ramp) {
			case LONG -> LONG;
			case SHORT -> SHORT;
		};
	}

}
