package ivan.zelezinski.ascii;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ConvertJobStore {

	static final Duration TTL = Duration.ofMinutes(15);
	static final int MAX_JOBS = 32;
	static final long MAX_STORED_BYTES = 128L * 1024 * 1024;

	private final ConcurrentHashMap<String, ConvertJob> jobs = new ConcurrentHashMap<>();

	synchronized ConvertJob create(ConvertJobRequest request) {
		evictExpired();
		if (jobs.size() >= MAX_JOBS || exceedsByteCap(uploadBytes(request))) {
			throw new ConvertStoreFullException();
		}
		String id = UUID.randomUUID().toString();
		ConvertJob job = new ConvertJob(id, JobAccessTokens.create(), request, Instant.now());
		jobs.put(id, job);
		return job;
	}

	synchronized Optional<ConvertJob> find(String jobId) {
		evictExpired();
		return Optional.ofNullable(jobs.get(jobId));
	}

	ConvertJob require(String jobId) {
		return find(jobId).orElseThrow(ConvertJobNotFoundException::new);
	}

	synchronized void remove(String jobId) {
		jobs.remove(jobId);
	}

	synchronized boolean isFull() {
		evictExpired();
		return jobs.size() >= MAX_JOBS || storedBytes() >= MAX_STORED_BYTES;
	}

	private void evictExpired() {
		Instant cutoff = Instant.now().minus(TTL);
		jobs.entrySet().removeIf(entry -> entry.getValue().createdAt().isBefore(cutoff));
	}

	private boolean exceedsByteCap(int incoming) {
		return storedBytes() > MAX_STORED_BYTES - incoming;
	}

	private long storedBytes() {
		long total = 0;
		for (ConvertJob job : jobs.values()) {
			total += uploadBytes(job.request());
		}
		return total;
	}

	private static int uploadBytes(ConvertJobRequest request) {
		return Optional.ofNullable(request).map(ConvertJobRequest::bytes).map(bytes -> bytes.length).orElse(0);
	}

}
