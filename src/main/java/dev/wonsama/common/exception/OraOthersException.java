package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL {@code WHEN OTHERS} 및 기타 미분류 SQL 오류 대응 예외.
 */
public class OraOthersException extends OraMigrationException {

    private static final long serialVersionUID = 1L;

    public OraOthersException(String message) {
        super(message, null, null);
    }

    public OraOthersException(String message, Throwable cause) {
        super(message, null, null, cause);
    }

    public OraOthersException(String message, Integer sqlCode, String legacyRef, Throwable cause) {
        super(message, sqlCode, legacyRef, cause);
    }
}
