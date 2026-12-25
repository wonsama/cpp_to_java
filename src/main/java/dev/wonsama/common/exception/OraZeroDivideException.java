package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code ZERO_DIVIDE} ({@code ORA-01476}, {@code SQLCODE = -1476}) 대응 예외.
 */
public class OraZeroDivideException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -1476;

    public OraZeroDivideException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraZeroDivideException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraZeroDivideException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
