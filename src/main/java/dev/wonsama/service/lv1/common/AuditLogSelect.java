package dev.wonsama.service.lv1.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.mapper.common.AuditLogReadMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_AUDIT_LOG} 조회 전담 1Lv Service (시퀀스 채번 포함).
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:25")
@LegacyNote("[EX-DBFUNC] SEQ_AUDIT_LOG.NEXTVAL 비-CALLABLE 래핑")
public class AuditLogSelect {

    private final AuditLogReadMapper auditLogReadMapper;

    public AuditLogSelect(AuditLogReadMapper auditLogReadMapper) {
        this.auditLogReadMapper = auditLogReadMapper;
    }

    /**
     * {@code SEQ_AUDIT_LOG.NEXTVAL} 채번.
     *
     * @return 다음 감사 로그 ID
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:25")
    @LegacyNote("[EX-DBFUNC] SEQ_AUDIT_LOG.NEXTVAL 비-CALLABLE 래핑")
    public Long selectOneNextAuditLogId() {
        return auditLogReadMapper.selectOneNextAuditLogId();
    }
}
