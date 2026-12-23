package ivan.zelezinski.ascii;

public class ExportJobNotFoundException extends RuntimeException {

	public ExportJobNotFoundException() {
		super("export-job-not-found");
	}

}
