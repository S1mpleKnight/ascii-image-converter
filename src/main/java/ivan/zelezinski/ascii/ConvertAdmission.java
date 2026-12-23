package ivan.zelezinski.ascii;

import org.springframework.stereotype.Component;

@Component
public class ConvertAdmission {

	private final ConvertJobStore convertJobStore;
	private final ExportJobStore exportJobStore;
	private final ConvertJobQueue convertJobQueue;
	private final ConvertWorkLimiter convertWorkLimiter;

	public ConvertAdmission(
			ConvertJobStore convertJobStore,
			ExportJobStore exportJobStore,
			ConvertJobQueue convertJobQueue,
			ConvertWorkLimiter convertWorkLimiter) {
		this.convertJobStore = convertJobStore;
		this.exportJobStore = exportJobStore;
		this.convertJobQueue = convertJobQueue;
		this.convertWorkLimiter = convertWorkLimiter;
	}

	void rejectIfCannotQueueConvert() {
		if (convertJobStore.isFull()) {
			throw new ConvertStoreFullException();
		}
		if (!convertJobQueue.hasCapacity()) {
			throw new ConvertQueueFullException();
		}
	}

	void rejectIfCannotStartSyncConvert() {
		rejectIfCannotQueueConvert();
		if (convertWorkLimiter.isBusy()) {
			throw new ConvertQueueFullException();
		}
	}

	void rejectIfCannotAcceptExport() {
		if (exportJobStore.isFull()) {
			throw new ConvertStoreFullException();
		}
	}

}
