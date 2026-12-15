package cat.itacademy.rastro.Rastro_backend.post.service;

public class UpdatePersistenceAttempt {

    public enum Status { NOT_STARTED, ACTIVE, COMMITTED, ROLLED_BACK, UNKNOWN }

    private Status status = Status.NOT_STARTED;
    private String previousPhotoUrl;
    private String previousPhotoPublicId;

    public Status status() {
        return status;
    }

    public void status(Status status) {
        this.status = status;
    }

    public String previousPhotoUrl() {
        return previousPhotoUrl;
    }

    public String previousPhotoPublicId() {
        return previousPhotoPublicId;
    }

    public void previousPhoto(String url, String publicId) {
        this.previousPhotoUrl = url;
        this.previousPhotoPublicId = publicId;
    }

}
