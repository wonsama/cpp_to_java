package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code RAISE_APPLICATION_ERROR(-20xxx, ...)} 대응 사용자 정의 예외.
 */
public class OraApplicationException extends OraMigrationException {

    private static final long serialVersionUID = 1L;

    public OraApplicationException(int errorCode, String message) {
        super(message, errorCode, null);
    }

    public OraApplicationException(int errorCode, String message, String legacyRef) {
        super(message, errorCode, legacyRef);
    }

    public OraApplicationException(int errorCode, String message, String legacyRef, Throwable cause) {
        super(message, errorCode, legacyRef, cause);
    }

    public int getErrorCode() {
        return getSqlCode() != null ? getSqlCode() : 0;
    }
}
