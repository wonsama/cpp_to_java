package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.AuditLogInsertReq;
import dev.wonsama.service.lv1.common.AuditLogSelect;
import dev.wonsama.service.lv1.common.AuditLogUpdate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Locale;

/**
 * 감사 로그 기록 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG}의 {@code PRAGMA AUTONOMOUS_TRANSACTION}을
 * 별도 Spring Bean + {@link Propagation#REQUIRES_NEW}로 분리하여 상위 트랜잭션 롤백 시에도 감사 로그가 보존되도록 한다.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:3-39")
@LegacyNote("[EX-TX] [EX-DBFUNC] [DDL-INFERRED] AUTONOMOUS_TRANSACTION -> 별도 Spring Bean REQUIRES_NEW 분리(self-invocation 금지), SEQ_AUDIT_LOG.NEXTVAL은 AuditLogSelect 래핑. TB_AUDIT_LOG 길이·NULLABLE·정밀도 확인 필요 (UC-DDL-01)")
public class WriteAuditLogProcedure {

    private static final Logger log = LoggerFactory.getLogger(WriteAuditLogProcedure.class);

    private static final int MAX_PKG_NAME_LEN = 50;
    private static final int MAX_PROC_NAME_LEN = 80;
    private static final int MAX_REF_KEY_LEN = 50;
    private static final int MAX_LOG_MSG_LEN = 1000;

    private final AuditLogSelect auditLogSelect;
    private final AuditLogUpdate auditLogUpdate;

    public WriteAuditLogProcedure(AuditLogSelect auditLogSelect, AuditLogUpdate auditLogUpdate) {
        this.auditLogSelect = auditLogSelect;
        this.auditLogUpdate = auditLogUpdate;
    }

    /**
     * 독립 트랜잭션({@code REQUIRES_NEW})으로 감사 로그를 등록한다.
     *
     * <p>PL/SQL의 {@code WHEN OTHERS THEN ROLLBACK} 동작과 동일하게,
     * 내부 예외 발생 시 현재 {@code REQUIRES_NEW} 트랜잭션만 rollback-only 표시하고 예외를 상위 호출자로 전파하지 않는다.
     *
     * @param pkgName  패키지명 (최대 50자, 기본 {@code "UNKNOWN"})
     * @param procName 프로시저/함수명 (최대 80자, 기본 {@code "UNKNOWN"})
     * @param logLevel 로그 레벨 ({@code INFO}/{@code WARN}/{@code ERROR}, 그 외/null은 {@code "INFO"})
     * @param errCode  오류 코드 (nullable)
     * @param refKey   참조 키 (최대 50자, nullable)
     * @param logMsg   로그 메시지 (최대 1000자, 기본 {@code "(empty message)"})
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:3-39")
    @LegacyNote("[EX-TX] [EX-DBFUNC] WHEN OTHERS THEN ROLLBACK 동등성: catch 시 rollbackOnly 설정 후 예외 전파 금지")
    public void writeAuditLog(String pkgName, String procName, String logLevel,
                              Integer errCode, String refKey, String logMsg) {
        try {
            String safeLevel = normalizeLevel(logLevel);
            String safePkgName = truncate(nvl(pkgName, "UNKNOWN"), MAX_PKG_NAME_LEN);
            String safeProcName = truncate(nvl(procName, "UNKNOWN"), MAX_PROC_NAME_LEN);
            String safeRefKey = isOracleNull(refKey) ? null : truncate(refKey, MAX_REF_KEY_LEN);
            String safeMsg = truncate(nvl(logMsg, "(empty message)"), MAX_LOG_MSG_LEN);

            Long logId = auditLogSelect.selectOneNextAuditLogId();
            AuditLogInsertReq req = new AuditLogInsertReq(
                    logId,
                    safePkgName,
                    safeProcName,
                    safeLevel,
                    errCode,
                    safeRefKey,
                    safeMsg
            );
            auditLogUpdate.insertAuditLog(req);
        } catch (RuntimeException ex) {
            markRollbackOnlyIfActive();
            log.warn("Failed to write audit log (pkg={}, proc={}, refKey={}): {}",
                    pkgName, procName, refKey, ex.getMessage());
        }
    }

    private String normalizeLevel(String logLevel) {
        String safeLevel = nvl(logLevel, "INFO").toUpperCase(Locale.ROOT);
        if (!"INFO".equals(safeLevel) && !"WARN".equals(safeLevel) && !"ERROR".equals(safeLevel)) {
            return "INFO";
        }
        return safeLevel;
    }

    private String nvl(String value, String defaultValue) {
        return isOracleNull(value) ? defaultValue : value;
    }

    private boolean isOracleNull(String value) {
        return value == null || value.isEmpty();
    }

    private String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }

    private void markRollbackOnlyIfActive() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            try {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            } catch (NoTransactionException ignore) {
                // 트랜잭션 컨텍스트 미존재(단위 테스트 등) 시 무시
            }
        }
    }
}
