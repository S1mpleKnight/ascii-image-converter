package ivan.zelezinski.ascii;

public record ExportJobView(
		String exportJobId,
		ConvertJobStatus status,
		ConvertJobProblem problem) {
}
