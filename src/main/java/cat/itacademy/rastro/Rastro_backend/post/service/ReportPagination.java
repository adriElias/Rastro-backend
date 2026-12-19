package cat.itacademy.rastro.Rastro_backend.post.service;

/** Shared query parameter validation for public report listings. */
public final class ReportPagination {
    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 12;
    public static final int MAX_SIZE = 50;

    private ReportPagination() {}

    public static int page(String value) {
        try {
            int page = Integer.parseInt(value);
            if (page < 0) throw new NumberFormatException();
            return page;
        } catch (NumberFormatException exception) {
            throw new ReportPaginationException("page", "must be a non-negative integer");
        }
    }

    public static int size(String value) {
        try {
            int size = Integer.parseInt(value);
            if (size < 1 || size > MAX_SIZE) throw new NumberFormatException();
            return size;
        } catch (NumberFormatException exception) {
            throw new ReportPaginationException("size", "must be between 1 and 50");
        }
    }
}
