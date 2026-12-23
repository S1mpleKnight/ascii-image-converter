package ivan.zelezinski.ascii;

public record ExportResultMessage(
		String exportJobId,
		String status,
		String contentType,
		String fileName,
		ConvertJobProblem problem) {
}
