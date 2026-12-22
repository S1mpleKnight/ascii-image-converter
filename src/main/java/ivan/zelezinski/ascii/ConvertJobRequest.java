package ivan.zelezinski.ascii;

import java.util.Optional;

public record ConvertJobRequest(
		byte[] bytes,
		int width,
		Optional<Integer> height,
		Background background,
		Ramp ramp) {
}
