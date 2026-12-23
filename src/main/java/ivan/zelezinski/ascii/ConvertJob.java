package ivan.zelezinski.ascii;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;

final class ConvertJob {

	private final String id;
	private final String accessToken;
	private ConvertJobRequest request;
	private final Instant createdAt;
	private final CountDownLatch done = new CountDownLatch(1);
	private ConvertJobStatus status;
	private ConvertResponse result;
	private String failureCode;
	private int failureStatus;

	ConvertJob(String id, String accessToken, ConvertJobRequest request, Instant createdAt) {
		this.id = id;
		this.accessToken = accessToken;
		this.request = request;
		this.createdAt = createdAt;
		this.status = ConvertJobStatus.QUEUED;
	}

	String id() {
		return id;
	}

	String accessToken() {
		return accessToken;
	}

	synchronized ConvertJobRequest request() {
		return request;
	}

	synchronized void releaseUpload() {
		ConvertJobRequest current = request;
		if (current.bytes().length == 0) {
			return;
		}
		request = new ConvertJobRequest(
				new byte[0],
				current.width(),
				current.height(),
				current.background(),
				current.options(),
				current.fileName());
	}

	Instant createdAt() {
		return createdAt;
	}

	synchronized ConvertJobStatus status() {
		return status;
	}

	synchronized boolean tryStart() {
		if (status != ConvertJobStatus.QUEUED) {
			return false;
		}
		status = ConvertJobStatus.RUNNING;
		return true;
	}

	synchronized void succeed(ConvertResponse convertResponse) {
		this.result = convertResponse;
		this.status = ConvertJobStatus.SUCCEEDED;
		done.countDown();
	}

	synchronized void fail(String code, int httpStatus) {
		this.failureCode = code;
		this.failureStatus = httpStatus;
		this.status = ConvertJobStatus.FAILED;
		done.countDown();
	}

	void awaitDone() throws InterruptedException {
		done.await();
	}

	synchronized Optional<ConvertResponse> result() {
		return Optional.ofNullable(result);
	}

	synchronized Optional<ConvertExportSource> exportSource() {
		if (status != ConvertJobStatus.SUCCEEDED) {
			return Optional.empty();
		}
		ConvertResponse sheet = result;
		if (sheet == null) {
			return Optional.empty();
		}
		String algorithm = request.options().algorithm() == Algorithm.BRAILLE ? "braille" : "brightness";
		String background = request.background() == Background.LIGHT ? "light" : "dark";
		String fileName = Optional.ofNullable(request.fileName()).orElse("");
		return Optional.of(new ConvertExportSource(
				sheet.ascii(),
				sheet.width(),
				sheet.height(),
				background,
				algorithm,
				fileName));
	}

	synchronized Optional<String> failureCode() {
		return Optional.ofNullable(failureCode);
	}

	synchronized int failureStatus() {
		return failureStatus;
	}

}
