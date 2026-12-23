package ivan.zelezinski.ascii;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "in-process", matchIfMissing = true)
public class InProcessConvertJobQueue implements ConvertJobQueue {

	static final int CAPACITY = 16;

	private final BlockingQueue<String> queue = new LinkedBlockingQueue<>(CAPACITY);

	@Override
	public void enqueue(String jobId) {
		if (!queue.offer(jobId)) {
			throw new ConvertQueueFullException();
		}
	}

	@Override
	public boolean hasCapacity() {
		return queue.remainingCapacity() > 0;
	}

	String take() throws InterruptedException {
		return queue.poll(250, TimeUnit.MILLISECONDS);
	}

}
