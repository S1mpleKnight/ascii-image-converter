package ivan.zelezinski.ascii;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "in-process", matchIfMissing = true)
public class InProcessConvertJobWorker implements DisposableBean {

	private final InProcessConvertJobQueue queue;
	private final ConvertJobService convertJobService;
	private final ConvertWorkLimiter limiter;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "convert-job-worker");
		thread.setDaemon(true);
		return thread;
	});
	private volatile boolean running = true;

	public InProcessConvertJobWorker(
			InProcessConvertJobQueue queue,
			ConvertJobService convertJobService,
			ConvertWorkLimiter limiter) {
		this.queue = queue;
		this.convertJobService = convertJobService;
		this.limiter = limiter;
		worker.submit(this::loop);
	}

	@Override
	public void destroy() throws InterruptedException {
		running = false;
		worker.shutdownNow();
		worker.awaitTermination(5, TimeUnit.SECONDS);
	}

	private void loop() {
		while (running) {
			try {
				String jobId = queue.take();
				if (jobId != null) {
					limiter.acquire();
					try {
						convertJobService.process(jobId);
					} finally {
						limiter.release();
					}
				}
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

}
