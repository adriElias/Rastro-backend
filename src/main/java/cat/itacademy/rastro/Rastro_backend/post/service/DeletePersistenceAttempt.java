package cat.itacademy.rastro.Rastro_backend.post.service;

public class DeletePersistenceAttempt {
    public enum Status { NOT_STARTED, ACTIVE, COMMITTED, ROLLED_BACK, UNKNOWN }

    private volatile Status status = Status.NOT_STARTED;
    private volatile String photoPublicId;

    public Status status() { return status; }
    public void status(Status status) { this.status = status; }
    public String photoPublicId() { return photoPublicId; }
    public void photoPublicId(String photoPublicId) { this.photoPublicId = photoPublicId; }
}
