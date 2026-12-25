package dev.wonsama.common.exception;

/**
 * Oracle PL/SQL 예외 전환을 위한 공통 Unchecked 부모 예외.
 *
 * <p>Spring {@code @Transactional} 자동 롤백과 PL/SQL 미처리 예외 전파 동등성을 유지하기 위해
 * {@link RuntimeException}을 상속한다.
 */
public class OraMigrationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final Integer sqlCode;
    private final String legacyRef;

    public OraMigrationException(String message) {
        this(message, null, null, null);
    }

    public OraMigrationException(String message, Throwable cause) {
        this(message, null, null, cause);
    }

    public OraMigrationException(String message, Integer sqlCode, String legacyRef) {
        this(message, sqlCode, legacyRef, null);
    }

    public OraMigrationException(String message, Integer sqlCode, String legacyRef, Throwable cause) {
        super(message, cause);
        this.sqlCode = sqlCode;
        this.legacyRef = legacyRef;
    }

    public Integer getSqlCode() {
        return sqlCode;
    }

    public String getLegacyRef() {
        return legacyRef;
    }
}
