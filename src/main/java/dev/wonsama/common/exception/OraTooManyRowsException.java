package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code TOO_MANY_ROWS} ({@code ORA-01422}, {@code SQLCODE = -1422}) 대응 예외.
 */
public class OraTooManyRowsException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -1422;

    public OraTooManyRowsException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraTooManyRowsException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraTooManyRowsException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
