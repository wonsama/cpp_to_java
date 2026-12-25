package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code NO_DATA_FOUND} ({@code ORA-01403}, {@code SQLCODE = 100}) 대응 예외.
 *
 * <p>{@code WHEN NO_DATA_FOUND THEN NULL;} 패턴은 예외를 던지지 않고 {@code null}을 직접 처리하는 것을 권장한다.
 */
public class OraNoDataFoundException extends OraMigrationException {

    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_SQL_CODE = 100;

    public OraNoDataFoundException(String message) {
        super(message, DEFAULT_SQL_CODE, null);
    }

    public OraNoDataFoundException(String message, String legacyRef) {
        super(message, DEFAULT_SQL_CODE, legacyRef);
    }

    public OraNoDataFoundException(String message, String legacyRef, Throwable cause) {
        super(message, DEFAULT_SQL_CODE, legacyRef, cause);
    }
}
