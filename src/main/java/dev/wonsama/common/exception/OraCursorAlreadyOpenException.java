package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code CURSOR_ALREADY_OPEN} ({@code ORA-06511}, {@code SQLCODE = -6511}) 대응 예외.
 */
public class OraCursorAlreadyOpenException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -6511;

    public OraCursorAlreadyOpenException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraCursorAlreadyOpenException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraCursorAlreadyOpenException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
