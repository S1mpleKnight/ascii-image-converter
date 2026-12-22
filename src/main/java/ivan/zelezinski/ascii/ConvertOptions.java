package ivan.zelezinski.ascii;

public record ConvertOptions(Algorithm algorithm, Ramp ramp, boolean algorithmSpecified) {

	public static ConvertOptions legacy(Ramp ramp) {
		return new ConvertOptions(Algorithm.BRIGHTNESS, ramp, false);
	}

	public boolean usesBrailleAspect() {
		return algorithmSpecified && algorithm == Algorithm.BRAILLE;
	}
}
