package dev.wonsama.mapper.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.AuditLogInsertReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_AUDIT_LOG} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:3-39")
@LegacyNote("[EX-TX] REQUIRES_NEW 분리는 상위 계층에서 수행")
public interface AuditLogCudMapper {

    /**
     * {@code TB_AUDIT_LOG} 감사 로그 단건 등록.
     *
     * @param req 감사 로그 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:22-33")
    int insertAuditLog(AuditLogInsertReq req);
}
