package ivan.zelezinski.ascii;

import java.util.Optional;

public record ConvertJobRequest(
		byte[] bytes,
		int width,
		Optional<Integer> height,
		Background background,
		ConvertOptions options,
		String fileName) {

	public Ramp ramp() {
		return options.ramp();
	}
}
