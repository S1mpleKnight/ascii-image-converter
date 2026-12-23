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

	private final ConcurrentHashMap<String, ConvertJob> jobs = new ConcurrentHashMap<>();

	synchronized ConvertJob create(ConvertJobRequest request) {
		evictExpired();
		if (jobs.size() >= MAX_JOBS) {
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
		return jobs.size() >= MAX_JOBS;
	}

	private void evictExpired() {
		Instant cutoff = Instant.now().minus(TTL);
		jobs.entrySet().removeIf(entry -> entry.getValue().createdAt().isBefore(cutoff));
	}

}
