package ivan.zelezinski.ascii;

public record ConvertJobView(
		String jobId,
		ConvertJobStatus status,
		String ascii,
		Integer width,
		Integer height,
		ConvertJobProblem problem) {
}
