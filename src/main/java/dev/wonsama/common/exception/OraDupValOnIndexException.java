package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code DUP_VAL_ON_INDEX} ({@code ORA-00001}, {@code SQLCODE = -1}) 대응 예외.
 */
public class OraDupValOnIndexException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -1;

    public OraDupValOnIndexException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraDupValOnIndexException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraDupValOnIndexException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
