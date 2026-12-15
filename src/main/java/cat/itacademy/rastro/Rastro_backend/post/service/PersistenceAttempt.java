package cat.itacademy.rastro.Rastro_backend.post.service;

final class PersistenceAttempt {

    enum Status { NOT_STARTED, ACTIVE, COMMITTED, ROLLED_BACK }

    private volatile Status status = Status.NOT_STARTED;
    private volatile LostReportResult result;

    Status status() {
        return status;
    }

    void status(Status status) {
        this.status = status;
    }

    LostReportResult result() {
        return result;
    }

    void result(LostReportResult result) {
        this.result = result;
    }
}
