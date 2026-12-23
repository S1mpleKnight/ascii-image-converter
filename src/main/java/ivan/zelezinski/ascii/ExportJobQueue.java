package ivan.zelezinski.ascii;

public interface ExportJobQueue {

	void enqueue(ExportJobMessage message);

}
