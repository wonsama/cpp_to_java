package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code INVALID_CURSOR} ({@code ORA-01001}, {@code SQLCODE = -1001}) 대응 예외.
 */
public class OraInvalidCursorException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -1001;

    public OraInvalidCursorException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraInvalidCursorException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraInvalidCursorException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
