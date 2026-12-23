package ivan.zelezinski.ascii;

public record ExportJobAccepted(String exportJobId, String accessToken, ConvertJobStatus status) {
}
