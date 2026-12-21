package cat.itacademy.rastro.Rastro_backend.admin.application;

public interface AdminAuditPort {

    void record(AdminAuditEntry entry);
}
