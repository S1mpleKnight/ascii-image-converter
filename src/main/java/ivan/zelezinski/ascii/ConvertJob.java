package ivan.zelezinski.ascii;

import java.time.Instant;
import java.util.Optional;

final class ConvertJob {

	private final String id;
	private final ConvertJobRequest request;
	private final Instant createdAt;
	private ConvertJobStatus status;
	private ConvertResponse result;
	private String failureCode;
	private int failureStatus;

	ConvertJob(String id, ConvertJobRequest request, Instant createdAt) {
		this.id = id;
		this.request = request;
		this.createdAt = createdAt;
		this.status = ConvertJobStatus.QUEUED;
	}

	String id() {
		return id;
	}

	ConvertJobRequest request() {
		return request;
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
	}

	synchronized void fail(String code, int httpStatus) {
		this.failureCode = code;
		this.failureStatus = httpStatus;
		this.status = ConvertJobStatus.FAILED;
	}

	synchronized Optional<ConvertResponse> result() {
		return Optional.ofNullable(result);
	}

	synchronized Optional<String> failureCode() {
		return Optional.ofNullable(failureCode);
	}

	synchronized int failureStatus() {
		return failureStatus;
	}

}
