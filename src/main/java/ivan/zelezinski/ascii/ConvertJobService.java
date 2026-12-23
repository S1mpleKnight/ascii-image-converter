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
	private final ConvertAdmission admission;
	private final ConvertWorkLimiter limiter;
	private final MessageSource messageSource;

	public ConvertJobService(
			ConvertJobStore store,
			ConvertJobQueue queue,
			ConvertPipeline pipeline,
			ConvertAdmission admission,
			ConvertWorkLimiter limiter,
			MessageSource messageSource) {
		this.store = store;
		this.queue = queue;
		this.pipeline = pipeline;
		this.admission = admission;
		this.limiter = limiter;
		this.messageSource = messageSource;
	}

	public ConvertJobAccepted submit(ConvertJobRequest request) {
		admission.rejectIfCannotQueueConvert();
		ConvertJob job = store.create(request);
		try {
			queue.enqueue(job.id());
		} catch (RuntimeException ex) {
			store.remove(job.id());
			throw ex;
		}
		return new ConvertJobAccepted(job.id(), job.accessToken(), ConvertJobStatus.QUEUED);
	}

	public ConvertResponse convertNow(ConvertJobRequest request) throws IOException {
		admission.rejectIfCannotStartSyncConvert();
		if (!limiter.tryAcquire()) {
			throw new ConvertQueueFullException();
		}
		try {
			return pipeline.convert(request);
		} finally {
			limiter.release();
		}
	}

	public ConvertJobView view(String jobId, String accessToken, Locale locale) {
		ConvertJob job = store.require(jobId);
		if (!JobAccessTokens.matches(job.accessToken(), accessToken)) {
			throw new ConvertJobNotFoundException();
		}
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
		} finally {
			job.releaseUpload();
		}
	}

}
