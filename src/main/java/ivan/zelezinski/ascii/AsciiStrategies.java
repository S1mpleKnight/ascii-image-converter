package ivan.zelezinski.ascii;

import org.springframework.stereotype.Component;

@Component
public class AsciiStrategies {

	private final BrightnessStrategy brightness;
	private final BrailleStrategy braille;

	public AsciiStrategies(BrightnessStrategy brightness, BrailleStrategy braille) {
		this.brightness = brightness;
		this.braille = braille;
	}

	public AsciiStrategy strategy(ConvertOptions options) {
		if (!options.algorithmSpecified()) {
			return brightness;
		}
		return switch (options.algorithm()) {
			case BRIGHTNESS -> brightness;
			case BRAILLE -> braille;
		};
	}
}
