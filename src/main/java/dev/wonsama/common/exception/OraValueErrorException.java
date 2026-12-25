package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code VALUE_ERROR} ({@code ORA-06502}, {@code SQLCODE = -6502}) 대응 예외.
 */
public class OraValueErrorException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = -6502;

    public OraValueErrorException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraValueErrorException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraValueErrorException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
