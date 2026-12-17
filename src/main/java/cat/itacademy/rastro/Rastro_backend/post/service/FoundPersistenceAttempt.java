package cat.itacademy.rastro.Rastro_backend.post.service;

final class FoundPersistenceAttempt {
    enum Status { NOT_STARTED, ACTIVE, COMMITTED, ROLLED_BACK }
    private volatile Status status = Status.NOT_STARTED;
    private volatile FoundReportResult result;

    Status status() { return status; }
    void status(Status status) { this.status = status; }
    FoundReportResult result() { return result; }
    void result(FoundReportResult result) { this.result = result; }
}
