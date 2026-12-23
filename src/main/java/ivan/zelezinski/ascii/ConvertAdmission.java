package ivan.zelezinski.ascii;

import org.springframework.stereotype.Component;

@Component
public class ConvertAdmission {

	private final ConvertJobStore convertJobStore;
	private final ExportJobStore exportJobStore;
	private final ConvertJobQueue convertJobQueue;

	public ConvertAdmission(
			ConvertJobStore convertJobStore,
			ExportJobStore exportJobStore,
			ConvertJobQueue convertJobQueue) {
		this.convertJobStore = convertJobStore;
		this.exportJobStore = exportJobStore;
		this.convertJobQueue = convertJobQueue;
	}

	void rejectIfCannotQueueConvert() {
		if (convertJobStore.isFull()) {
			throw new ConvertStoreFullException();
		}
		if (!convertJobQueue.hasCapacity()) {
			throw new ConvertQueueFullException();
		}
	}

	void rejectIfCannotAcceptExport() {
		if (exportJobStore.isFull()) {
			throw new ConvertStoreFullException();
		}
	}

}
