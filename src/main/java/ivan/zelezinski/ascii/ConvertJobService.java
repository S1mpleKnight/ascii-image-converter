package ivan.zelezinski.ascii;

import java.io.IOException;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ConvertJobService {

	private final ConvertJobStore store;
	private final ConvertJobQueue queue;
	private final ConvertPipeline pipeline;
	private final MessageSource messageSource;

	public ConvertJobService(
			ConvertJobStore store,
			ConvertJobQueue queue,
			ConvertPipeline pipeline,
			MessageSource messageSource) {
		this.store = store;
		this.queue = queue;
		this.pipeline = pipeline;
		this.messageSource = messageSource;
	}

	public ConvertJobAccepted submit(ConvertJobRequest request) {
		ConvertJob job = store.create(request);
		try {
			queue.enqueue(job.id());
		} catch (RuntimeException ex) {
			job.fail("queue-full", HttpStatus.SERVICE_UNAVAILABLE.value());
			throw ex;
		}
		return new ConvertJobAccepted(job.id(), ConvertJobStatus.QUEUED);
	}

	public ConvertJobView view(String jobId, Locale locale) {
		ConvertJob job = store.require(jobId);
		ConvertJobStatus status = job.status();
		if (status == ConvertJobStatus.SUCCEEDED) {
			ConvertResponse result = job.result().orElseThrow();
			return new ConvertJobView(job.id(), status, result.ascii(), result.width(), result.height(), null);
		}
		if (status == ConvertJobStatus.FAILED) {
			String code = job.failureCode().orElse("convert-failed");
			ConvertJobProblem problem = new ConvertJobProblem(
					messageSource.getMessage(code + ".title", null, locale),
					messageSource.getMessage(code + ".detail", null, locale),
					job.failureStatus());
			return new ConvertJobView(job.id(), status, null, null, null, problem);
		}
		return new ConvertJobView(job.id(), status, null, null, null, null);
	}

	public void process(String jobId) {
		ConvertJob job = store.find(jobId).orElse(null);
		if (job == null || !job.tryStart()) {
			return;
		}
		ConvertJobRequest request = job.request();
		try {
			ConvertResponse result = pipeline.convert(request);
			job.succeed(result);
		} catch (ImageTooLargeException ex) {
			job.fail("image-too-large", HttpStatus.CONTENT_TOO_LARGE.value());
		} catch (UnreadableImageException | IOException ex) {
			job.fail("unreadable-image", HttpStatus.UNPROCESSABLE_CONTENT.value());
		} catch (InvalidConvertRequestException ex) {
			job.fail(ex.getCode(), HttpStatus.BAD_REQUEST.value());
		} catch (RuntimeException ex) {
			job.fail("convert-failed", HttpStatus.INTERNAL_SERVER_ERROR.value());
		}
	}

}
