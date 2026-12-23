package ivan.zelezinski.ascii;

import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ExportJobService {

	private final ConvertJobStore convertJobStore;
	private final ExportJobStore exportJobStore;
	private final ExportJobQueue queue;
	private final ConvertAdmission admission;
	private final FileManagementClient fileManagementClient;
	private final MessageSource messageSource;

	public ExportJobService(
			ConvertJobStore convertJobStore,
			ExportJobStore exportJobStore,
			ExportJobQueue queue,
			ConvertAdmission admission,
			FileManagementClient fileManagementClient,
			MessageSource messageSource) {
		this.convertJobStore = convertJobStore;
		this.exportJobStore = exportJobStore;
		this.queue = queue;
		this.admission = admission;
		this.fileManagementClient = fileManagementClient;
		this.messageSource = messageSource;
	}

	public ExportJobAccepted submit(ExportJobSubmitRequest request, String accessToken) {
		ExportFormat exportFormat = ExportFormat.parse(
				Optional.ofNullable(request).map(ExportJobSubmitRequest::format).orElse(null));
		String convertJobId = Optional.ofNullable(request).map(ExportJobSubmitRequest::convertJobId).orElse(null);
		if (convertJobId == null || convertJobId.isBlank()) {
			throw new ConvertJobNotFoundException();
		}
		ConvertJob convertJob = convertJobStore.require(convertJobId);
		if (!JobAccessTokens.matches(convertJob.accessToken(), accessToken)) {
			throw new ConvertJobNotFoundException();
		}
		ConvertExportSource source = convertJob.exportSource().orElseThrow(ConvertJobNotReadyException::new);
		admission.rejectIfCannotAcceptExport();
		ExportJob job = exportJobStore.create(exportFormat.parameter());
		String downloadName = ExportFileName.of(source.fileName(), exportFormat.extension());
		ExportJobMessage message = new ExportJobMessage(
				job.id(),
				source.ascii(),
				source.width(),
				source.height(),
				source.background(),
				source.algorithm(),
				exportFormat.parameter(),
				downloadName,
				job.createdAt(),
				job.accessToken());
		try {
			queue.enqueue(message);
			job.markRunning();
		} catch (ExportUnavailableException ex) {
			exportJobStore.remove(job.id());
			throw ex;
		} catch (ConvertQueueUnavailableException ex) {
			exportJobStore.remove(job.id());
			throw ex;
		} catch (RuntimeException ex) {
			exportJobStore.remove(job.id());
			throw ex;
		}
		return new ExportJobAccepted(job.id(), job.accessToken(), job.status());
	}

	public ExportJobView view(String exportJobId, String accessToken, Locale locale) {
		ExportJob job = requireExportJob(exportJobId, accessToken);
		ConvertJobStatus status = job.status();
		if (status == ConvertJobStatus.FAILED) {
			return new ExportJobView(job.id(), status, problem(job, locale));
		}
		return new ExportJobView(job.id(), status, null);
	}

	public ExportJobFile file(String exportJobId, String accessToken, Locale locale) {
		ExportJob job = requireExportJob(exportJobId, accessToken);
		ConvertJobStatus status = job.status();
		if (status == ConvertJobStatus.FAILED) {
			throw new ExportFailedException(problem(job, locale));
		}
		if (status != ConvertJobStatus.SUCCEEDED) {
			throw new ExportNotReadyException();
		}
		byte[] bytes = fileManagementClient.fetch(job.id(), job.accessToken());
		String contentType = job.contentType().orElse("application/octet-stream");
		String fileName = job.fileName().orElse("ascii." + job.format());
		return new ExportJobFile(bytes, contentType, fileName);
	}

	public void apply(ExportResultMessage message) {
		String exportJobId = Optional.ofNullable(message).map(ExportResultMessage::exportJobId).orElse(null);
		if (exportJobId == null || exportJobId.isBlank()) {
			return;
		}
		ExportJob job = exportJobStore.find(exportJobId).orElse(null);
		if (job == null || job.finished()) {
			return;
		}
		String status = Optional.ofNullable(message.status()).orElse("");
		if ("SUCCEEDED".equals(status)) {
			job.succeed(
					Optional.ofNullable(message.contentType()).orElse("application/octet-stream"),
					Optional.ofNullable(message.fileName()).orElse("ascii." + job.format()));
			return;
		}
		if ("FAILED".equals(status)) {
			ConvertJobProblem remote = message.problem();
			if (remote == null) {
				job.fail("export-failed", HttpStatus.INTERNAL_SERVER_ERROR.value());
			} else {
				job.fail(knownProblem(remote));
			}
		}
	}

	private static ConvertJobProblem knownProblem(ConvertJobProblem remote) {
		int status = remote.status();
		if (status != HttpStatus.BAD_REQUEST.value()
				&& status != HttpStatus.CONFLICT.value()
				&& status != HttpStatus.CONTENT_TOO_LARGE.value()
				&& status != HttpStatus.INTERNAL_SERVER_ERROR.value()
				&& status != HttpStatus.SERVICE_UNAVAILABLE.value()) {
			status = HttpStatus.INTERNAL_SERVER_ERROR.value();
		}
		return new ConvertJobProblem(remote.title(), remote.detail(), status);
	}

	private ExportJob requireExportJob(String exportJobId, String accessToken) {
		ExportJob job = exportJobStore.require(exportJobId);
		if (!JobAccessTokens.matches(job.accessToken(), accessToken)) {
			throw new ExportJobNotFoundException();
		}
		return job;
	}

	private ConvertJobProblem problem(ExportJob job, Locale locale) {
		Optional<ConvertJobProblem> remote = job.remoteProblem();
		if (remote.isPresent()) {
			return remote.get();
		}
		String code = job.failureCode().orElse("export-failed");
		return new ConvertJobProblem(
				messageSource.getMessage(code + ".title", null, locale),
				messageSource.getMessage(code + ".detail", null, locale),
				job.failureStatus());
	}

}
