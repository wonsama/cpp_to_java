package dev.wonsama.dto.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * {@code TB_AUDIT_LOG} 등록 요청 DTO.
 *
 * <p>DDL 미제공 상태에서 {@code PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG} DML 단서를 기반으로 역추론하였다.
 */
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:3-39")
@LegacyNote("[DDL-INFERRED] TB_AUDIT_LOG 컬럼 길이·NULLABLE·LOG_ID 정밀도 확인 필요 (UC-DDL-01)")
public class AuditLogInsertReq {

    @LegacyNote("[DDL-INFERRED] LOG_ID NUMBER (SEQ_AUDIT_LOG.NEXTVAL) — 정밀도 확인 필요")
    private Long logId;

    @LegacyNote("[DDL-INFERRED] PKG_NAME VARCHAR2(50) (SUBSTR 근거)")
    private String pkgName;

    @LegacyNote("[DDL-INFERRED] PROC_NAME VARCHAR2(80) (SUBSTR 근거)")
    private String procName;

    @LegacyNote("[DDL-INFERRED] LOG_LEVEL VARCHAR2(10) ('INFO'|'WARN'|'ERROR')")
    private String logLevel;

    @LegacyNote("[DDL-INFERRED] ERR_CODE NUMBER — NULLABLE 확인 필요")
    private Integer errCode;

    @LegacyNote("[DDL-INFERRED] REF_KEY VARCHAR2(50) (SUBSTR 근거) — NULLABLE 확인 필요")
    private String refKey;

    @LegacyNote("[DDL-INFERRED] LOG_MSG VARCHAR2(1000) (SUBSTR 근거)")
    private String logMsg;

    public AuditLogInsertReq() {
    }

    public AuditLogInsertReq(Long logId, String pkgName, String procName, String logLevel,
                             Integer errCode, String refKey, String logMsg) {
        this.logId = logId;
        this.pkgName = pkgName;
        this.procName = procName;
        this.logLevel = logLevel;
        this.errCode = errCode;
        this.refKey = refKey;
        this.logMsg = logMsg;
    }

    public Long getLogId() {
        return logId;
    }

    public void setLogId(Long logId) {
        this.logId = logId;
    }

    public String getPkgName() {
        return pkgName;
    }

    public void setPkgName(String pkgName) {
        this.pkgName = pkgName;
    }

    public String getProcName() {
        return procName;
    }

    public void setProcName(String procName) {
        this.procName = procName;
    }

    public String getLogLevel() {
        return logLevel;
    }

    public void setLogLevel(String logLevel) {
        this.logLevel = logLevel;
    }

    public Integer getErrCode() {
        return errCode;
    }

    public void setErrCode(Integer errCode) {
        this.errCode = errCode;
    }

    public String getRefKey() {
        return refKey;
    }

    public void setRefKey(String refKey) {
        this.refKey = refKey;
    }

    public String getLogMsg() {
        return logMsg;
    }

    public void setLogMsg(String logMsg) {
        this.logMsg = logMsg;
    }
}
