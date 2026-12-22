package ivan.zelezinski.ascii;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ProcessFfmpegClient implements FfmpegClient {

	private static final List<VideoEncoder> ENCODER_PREFERENCE = List.of(
			new VideoEncoder("libx264", List.of("-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-preset", "veryfast")),
			new VideoEncoder("libopenh264", List.of("-c:v", "libopenh264", "-pix_fmt", "yuv420p", "-b:v", "2M")),
			new VideoEncoder("h264_mf", List.of("-c:v", "h264_mf", "-pix_fmt", "yuv420p", "-b:v", "2M")),
			new VideoEncoder("h264_nvenc", List.of("-c:v", "h264_nvenc", "-pix_fmt", "yuv420p", "-cq", "19")),
			new VideoEncoder("mpeg4", List.of("-c:v", "mpeg4", "-q:v", "3")));

	private final String ffmpegCommand;
	private final String ffprobeCommand;
	private final Duration probeTimeout;
	private final Duration workTimeout;

	public ProcessFfmpegClient(
			@Value("${ascii.ffmpeg.command:ffmpeg}") String ffmpegCommand,
			@Value("${ascii.ffprobe.command:ffprobe}") String ffprobeCommand,
			@Value("${ascii.ffmpeg.probe-timeout-seconds:15}") int probeTimeoutSeconds,
			@Value("${ascii.ffmpeg.work-timeout-seconds:120}") int workTimeoutSeconds) {
		this.ffmpegCommand = ffmpegCommand;
		this.ffprobeCommand = ffprobeCommand;
		this.probeTimeout = Duration.ofSeconds(probeTimeoutSeconds);
		this.workTimeout = Duration.ofSeconds(workTimeoutSeconds);
	}

	@Override
	public boolean available() {
		try {
			run(List.of(ffmpegCommand, "-version"), probeTimeout);
			run(List.of(ffprobeCommand, "-version"), probeTimeout);
			return true;
		} catch (RuntimeException ex) {
			return false;
		}
	}

	@Override
	public VideoProbe probe(Path input) {
		String output = run(List.of(
				ffprobeCommand,
				"-v", "error",
				"-select_streams", "v:0",
				"-show_entries", "stream=codec_name,width,height,avg_frame_rate,r_frame_rate,nb_frames,duration",
				"-show_entries", "format=format_name,duration",
				"-of", "default=noprint_wrappers=1",
				input.toAbsolutePath().toString()), probeTimeout);
		VideoProbe probe = FfprobeParser.parse(output);
		if (!FfprobeParser.formatAllowed(probe.formatName())) {
			throw new UnsupportedVideoException();
		}
		return probe;
	}

	@Override
	public void extractFrames(Path input, Path framesDir, VideoLimits limits) {
		try {
			Files.createDirectories(framesDir);
		} catch (IOException ex) {
			throw new UnreadableVideoException(ex);
		}
		run(List.of(
				ffmpegCommand,
				"-y",
				"-i", input.toAbsolutePath().toString(),
				"-t", String.valueOf(limits.maxDurationSeconds()),
				"-frames:v", String.valueOf(limits.maxFrames()),
				"-an",
				"-vsync", "0",
				framesDir.resolve("frame-%06d.png").toAbsolutePath().toString()), workTimeout);
	}

	@Override
	public VideoEncoder pickEncoder() {
		String encoders = run(List.of(ffmpegCommand, "-hide_banner", "-encoders"), probeTimeout)
				.toLowerCase(Locale.ROOT);
		for (VideoEncoder encoder : ENCODER_PREFERENCE) {
			if (encoders.contains(encoder.name().toLowerCase(Locale.ROOT))) {
				return encoder;
			}
		}
		throw new FfmpegUnavailableException();
	}

	@Override
	public void encode(Path framesDir, Path output, double frameRate, VideoEncoder encoder) {
		List<String> command = new ArrayList<>();
		command.add(ffmpegCommand);
		command.add("-y");
		command.add("-framerate");
		command.add(String.format(Locale.ROOT, "%.4f", frameRate));
		command.add("-i");
		command.add(framesDir.resolve("ascii-%06d.png").toAbsolutePath().toString());
		command.add("-an");
		command.addAll(encoder.arguments());
		command.add(output.toAbsolutePath().toString());
		run(command, workTimeout);
	}

	private String run(List<String> command, Duration timeout) {
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.redirectErrorStream(true);
		Process process;
		try {
			process = builder.start();
		} catch (IOException ex) {
			throw new FfmpegUnavailableException(ex);
		}
		CompletableFuture<byte[]> output = CompletableFuture.supplyAsync(() -> readFully(process));
		try {
			boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
			if (!finished) {
				process.destroyForcibly();
				throw new UnreadableVideoException();
			}
			String text = new String(output.join(), StandardCharsets.UTF_8);
			if (process.exitValue() != 0) {
				throw new UnreadableVideoException();
			}
			return text;
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			process.destroyForcibly();
			throw new UnreadableVideoException(ex);
		}
	}

	private static byte[] readFully(Process process) {
		try {
			return process.getInputStream().readAllBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
