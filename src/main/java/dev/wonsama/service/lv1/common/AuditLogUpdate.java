package dev.wonsama.service.lv1.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.AuditLogInsertReq;
import dev.wonsama.mapper.common.AuditLogCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_AUDIT_LOG} 변경(등록) 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:22-33")
@LegacyNote("[EX-TX] AUTONOMOUS_TRANSACTION(REQUIRES_NEW) 트랜잭션 분리는 상위 계층(2Lv Bean)에서 선언")
public class AuditLogUpdate {

    private final AuditLogCudMapper auditLogCudMapper;

    public AuditLogUpdate(AuditLogCudMapper auditLogCudMapper) {
        this.auditLogCudMapper = auditLogCudMapper;
    }

    /**
     * {@code TB_AUDIT_LOG} 단건 등록.
     *
     * @param req 감사 로그 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:22-33")
    public int insertAuditLog(AuditLogInsertReq req) {
        return auditLogCudMapper.insertAuditLog(req);
    }
}
