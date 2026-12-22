package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class VideoConverter {

	static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;

	private final AsciiConverter asciiConverter;
	private final AsciiGlyphRasterizer rasterizer;
	private final FfmpegClient ffmpegClient;
	private final VideoLimits limits;
	private final ReentrantLock lock = new ReentrantLock();

	public VideoConverter(
			AsciiConverter asciiConverter,
			AsciiGlyphRasterizer rasterizer,
			FfmpegClient ffmpegClient,
			@Value("${ascii.video.max-duration-seconds:30}") int maxDurationSeconds,
			@Value("${ascii.video.max-frames:900}") int maxFrames) {
		this.asciiConverter = asciiConverter;
		this.rasterizer = rasterizer;
		this.ffmpegClient = ffmpegClient;
		this.limits = new VideoLimits(maxDurationSeconds, maxFrames);
	}

	public byte[] convert(
			MultipartFile file,
			int width,
			Optional<Integer> height,
			Background background,
			Ramp ramp) {
		if (!ffmpegClient.available()) {
			throw new FfmpegUnavailableException();
		}
		lock.lock();
		try (VideoWorkspace workspace = VideoWorkspace.create()) {
			Path input = workspace.inputFile();
			file.transferTo(input);
			long size = Files.size(input);
			if (size == 0) {
				throw new InvalidConvertRequestException("missing-video");
			}
			if (size > MAX_VIDEO_BYTES) {
				throw new VideoUploadTooLargeException();
			}
			requireSupportedHeader(input);
			VideoProbe probe = ffmpegClient.probe(input);
			requireWithinLimits(probe);
			ffmpegClient.extractFrames(input, workspace.sourceFramesDir(), limits);
			List<Path> frames = listFrames(workspace.sourceFramesDir(), "frame-");
			if (frames.isEmpty()) {
				throw new UnreadableVideoException();
			}
			if (frames.size() > limits.maxFrames()) {
				throw new VideoTooLongException();
			}
			rasterizeFrames(frames, workspace.asciiFramesDir(), width, height, background, ramp);
			VideoEncoder encoder = ffmpegClient.pickEncoder();
			ffmpegClient.encode(workspace.asciiFramesDir(), workspace.outputFile(), probe.frameRate(), encoder);
			return Files.readAllBytes(workspace.outputFile());
		} catch (IOException ex) {
			throw new UnreadableVideoException(ex);
		} finally {
			lock.unlock();
		}
	}

	private void rasterizeFrames(
			List<Path> frames,
			Path asciiFramesDir,
			int width,
			Optional<Integer> height,
			Background background,
			Ramp ramp) throws IOException {
		Files.createDirectories(asciiFramesDir);
		Optional<Integer> resolvedHeight = height;
		int index = 1;
		for (Path frame : frames) {
			try (InputStream input = Files.newInputStream(frame)) {
				ConvertResponse converted = asciiConverter.convert(input, width, resolvedHeight, background, ramp);
				if (resolvedHeight.isEmpty()) {
					resolvedHeight = Optional.of(converted.height());
				}
				BufferedImage raster = rasterizer.rasterize(converted.ascii(), background);
				Path output = asciiFramesDir.resolve(String.format("ascii-%06d.png", index));
				ImageIO.write(raster, "png", output.toFile());
			}
			index++;
		}
	}

	private void requireWithinLimits(VideoProbe probe) {
		if (probe.durationSeconds() > limits.maxDurationSeconds()) {
			throw new VideoTooLongException();
		}
		if (probe.frameCount() > limits.maxFrames()) {
			throw new VideoTooLongException();
		}
		if (probe.width() > AsciiConverter.MAX_SOURCE_SIDE
				|| probe.height() > AsciiConverter.MAX_SOURCE_SIDE
				|| (long) probe.width() * probe.height() > AsciiConverter.MAX_SOURCE_PIXELS) {
			throw new ImageTooLargeException();
		}
	}

	private static void requireSupportedHeader(Path input) throws IOException {
		byte[] header = new byte[64];
		int read;
		try (InputStream stream = Files.newInputStream(input)) {
			read = stream.read(header);
		}
		if (read <= 0) {
			throw new InvalidConvertRequestException("missing-video");
		}
		byte[] sample = read == header.length ? header : java.util.Arrays.copyOf(header, read);
		if (!VideoFormat.isSupported(sample)) {
			throw new UnsupportedVideoException();
		}
	}

	private static List<Path> listFrames(Path directory, String prefix) throws IOException {
		List<Path> frames = new ArrayList<>();
		if (!Files.isDirectory(directory)) {
			return frames;
		}
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, prefix + "*.png")) {
			for (Path path : stream) {
				frames.add(path);
			}
		}
		frames.sort(Comparator.comparing(path -> path.getFileName().toString()));
		return frames;
	}

}
