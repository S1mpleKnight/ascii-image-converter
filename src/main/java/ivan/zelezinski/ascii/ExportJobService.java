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

	public ExportJobAccepted submit(ExportJobSubmitRequest request) {
		ExportFormat exportFormat = ExportFormat.parse(
				Optional.ofNullable(request).map(ExportJobSubmitRequest::format).orElse(null));
		String convertJobId = Optional.ofNullable(request).map(ExportJobSubmitRequest::convertJobId).orElse(null);
		if (convertJobId == null || convertJobId.isBlank()) {
			throw new ConvertJobNotFoundException();
		}
		ConvertJob convertJob = convertJobStore.require(convertJobId);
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
				job.createdAt());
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
		return new ExportJobAccepted(job.id(), job.status());
	}

	public ExportJobView view(String exportJobId, Locale locale) {
		ExportJob job = exportJobStore.require(exportJobId);
		ConvertJobStatus status = job.status();
		if (status == ConvertJobStatus.FAILED) {
			return new ExportJobView(job.id(), status, problem(job, locale));
		}
		return new ExportJobView(job.id(), status, null);
	}

	public ExportJobFile file(String exportJobId, Locale locale) {
		ExportJob job = exportJobStore.require(exportJobId);
		ConvertJobStatus status = job.status();
		if (status == ConvertJobStatus.FAILED) {
			throw new ExportFailedException(problem(job, locale));
		}
		if (status != ConvertJobStatus.SUCCEEDED) {
			throw new ExportNotReadyException();
		}
		byte[] bytes = fileManagementClient.fetch(job.id());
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
