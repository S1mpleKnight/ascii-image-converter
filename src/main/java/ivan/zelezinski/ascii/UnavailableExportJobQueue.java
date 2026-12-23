package ivan.zelezinski.ascii;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "in-process", matchIfMissing = true)
public class UnavailableExportJobQueue implements ExportJobQueue {

	@Override
	public void enqueue(ExportJobMessage message) {
		throw new ExportUnavailableException();
	}

}
