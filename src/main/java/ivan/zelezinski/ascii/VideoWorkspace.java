package ivan.zelezinski.ascii;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

final class VideoWorkspace implements AutoCloseable {

	private final Path root;

	private VideoWorkspace(Path root) {
		this.root = root;
	}

	static VideoWorkspace create() throws IOException {
		return new VideoWorkspace(Files.createTempDirectory("ascii-video-"));
	}

	Path inputFile() {
		return root.resolve("input.bin");
	}

	Path sourceFramesDir() {
		return root.resolve("source-frames");
	}

	Path asciiFramesDir() {
		return root.resolve("ascii-frames");
	}

	Path outputFile() {
		return root.resolve("ascii.mp4");
	}

	@Override
	public void close() {
		if (!Files.exists(root)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(root)) {
			walk.sorted(Comparator.reverseOrder()).forEach(VideoWorkspace::deleteQuietly);
		} catch (IOException ignored) {
			deleteQuietly(root);
		}
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException ignored) {
			path.toFile().deleteOnExit();
		}
	}

}
