package ivan.zelezinski.ascii;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ExportJobStore {

	static final Duration TTL = Duration.ofMinutes(15);
	static final int MAX_JOBS = 32;

	private final ConcurrentHashMap<String, ExportJob> jobs = new ConcurrentHashMap<>();
	private final Clock clock;
	private final FileManagementClient fileManagementClient;

	public ExportJobStore(Clock clock, FileManagementClient fileManagementClient) {
		this.clock = clock;
		this.fileManagementClient = fileManagementClient;
	}

	ExportJob create(String format) {
		List<String> expired = new ArrayList<>();
		ExportJob job;
		synchronized (this) {
			expired.addAll(removeExpired());
			if (jobs.size() >= MAX_JOBS) {
				job = null;
			} else {
				String id = UUID.randomUUID().toString();
				job = new ExportJob(id, JobAccessTokens.create(), format, clock.instant());
				jobs.put(id, job);
			}
		}
		deleteRemote(expired);
		if (job == null) {
			throw new ConvertStoreFullException();
		}
		return job;
	}

	Optional<ExportJob> find(String exportJobId) {
		List<String> expired;
		ExportJob job;
		synchronized (this) {
			expired = removeExpired();
			job = jobs.get(exportJobId);
		}
		deleteRemote(expired);
		return Optional.ofNullable(job);
	}

	ExportJob require(String exportJobId) {
		return find(exportJobId).orElseThrow(ExportJobNotFoundException::new);
	}

	synchronized void remove(String exportJobId) {
		jobs.remove(exportJobId);
	}

	boolean isFull() {
		List<String> expired;
		boolean full;
		synchronized (this) {
			expired = removeExpired();
			full = jobs.size() >= MAX_JOBS;
		}
		deleteRemote(expired);
		return full;
	}

	private List<String> removeExpired() {
		Instant cutoff = clock.instant().minus(TTL);
		List<String> expired = new ArrayList<>();
		jobs.entrySet().removeIf(entry -> {
			if (entry.getValue().createdAt().isBefore(cutoff)) {
				expired.add(entry.getKey());
				return true;
			}
			return false;
		});
		return expired;
	}

	private void deleteRemote(List<String> exportJobIds) {
		for (String exportJobId : exportJobIds) {
			fileManagementClient.delete(exportJobId);
		}
	}

}
