package ivan.zelezinski.ascii;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ExportJobStore {

	static final Duration TTL = Duration.ofMinutes(15);
	static final int MAX_JOBS = 32;

	private final ConcurrentHashMap<String, ExportJob> jobs = new ConcurrentHashMap<>();

	synchronized ExportJob create(String format) {
		evictExpired();
		if (jobs.size() >= MAX_JOBS) {
			throw new ConvertStoreFullException();
		}
		String id = UUID.randomUUID().toString();
		ExportJob job = new ExportJob(id, JobAccessTokens.create(), format, Instant.now());
		jobs.put(id, job);
		return job;
	}

	synchronized Optional<ExportJob> find(String exportJobId) {
		evictExpired();
		return Optional.ofNullable(jobs.get(exportJobId));
	}

	ExportJob require(String exportJobId) {
		return find(exportJobId).orElseThrow(ExportJobNotFoundException::new);
	}

	synchronized void remove(String exportJobId) {
		jobs.remove(exportJobId);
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
