package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code INVALID_NUMBER} ({@code ORA-01722}, {@code SQLCODE = -1722}) 대응 예외.
 */
public class OraInvalidNumberException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -1722;

    public OraInvalidNumberException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraInvalidNumberException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraInvalidNumberException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
