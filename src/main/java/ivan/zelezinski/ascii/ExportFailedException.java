package ivan.zelezinski.ascii;

public class ExportFailedException extends RuntimeException {

	private final ConvertJobProblem problem;

	public ExportFailedException(ConvertJobProblem problem) {
		super("export-failed");
		this.problem = problem;
	}

	public ConvertJobProblem getProblem() {
		return problem;
	}

}
