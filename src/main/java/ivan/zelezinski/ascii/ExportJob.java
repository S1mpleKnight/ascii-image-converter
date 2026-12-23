package ivan.zelezinski.ascii;

import java.time.Instant;
import java.util.Optional;

final class ExportJob {

	private final String id;
	private final String accessToken;
	private final Instant createdAt;
	private final String format;
	private ConvertJobStatus status;
	private String contentType;
	private String fileName;
	private String failureCode;
	private int failureStatus;
	private ConvertJobProblem remoteProblem;

	ExportJob(String id, String accessToken, String format, Instant createdAt) {
		this.id = id;
		this.accessToken = accessToken;
		this.format = format;
		this.createdAt = createdAt;
		this.status = ConvertJobStatus.QUEUED;
	}

	String id() {
		return id;
	}

	String accessToken() {
		return accessToken;
	}

	Instant createdAt() {
		return createdAt;
	}

	String format() {
		return format;
	}

	synchronized ConvertJobStatus status() {
		return status;
	}

	synchronized void markRunning() {
		if (status == ConvertJobStatus.QUEUED) {
			status = ConvertJobStatus.RUNNING;
		}
	}

	synchronized boolean finished() {
		return status == ConvertJobStatus.SUCCEEDED || status == ConvertJobStatus.FAILED;
	}

	synchronized void succeed(String contentType, String fileName) {
		if (finished()) {
			return;
		}
		this.contentType = contentType;
		this.fileName = fileName;
		this.status = ConvertJobStatus.SUCCEEDED;
	}

	synchronized void fail(String code, int httpStatus) {
		if (finished()) {
			return;
		}
		this.failureCode = code;
		this.failureStatus = httpStatus;
		this.remoteProblem = null;
		this.status = ConvertJobStatus.FAILED;
	}

	synchronized void fail(ConvertJobProblem problem) {
		if (finished()) {
			return;
		}
		this.remoteProblem = problem;
		this.failureCode = "export-failed";
		this.failureStatus = Optional.ofNullable(problem).map(ConvertJobProblem::status).orElse(500);
		this.status = ConvertJobStatus.FAILED;
	}

	synchronized Optional<String> contentType() {
		return Optional.ofNullable(contentType);
	}

	synchronized Optional<String> fileName() {
		return Optional.ofNullable(fileName);
	}

	synchronized Optional<String> failureCode() {
		return Optional.ofNullable(failureCode);
	}

	synchronized int failureStatus() {
		return failureStatus;
	}

	synchronized Optional<ConvertJobProblem> remoteProblem() {
		return Optional.ofNullable(remoteProblem);
	}

}
