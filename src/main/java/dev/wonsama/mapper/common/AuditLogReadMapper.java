package dev.wonsama.mapper.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_AUDIT_LOG} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:25")
@LegacyNote("[EX-DBFUNC] SEQ_AUDIT_LOG.NEXTVAL 비-CALLABLE SELECT 래핑 및 [EX-TX] REQUIRES_NEW 분리는 상위 계층에서 수행")
public interface AuditLogReadMapper {

    /**
     * {@code SEQ_AUDIT_LOG.NEXTVAL} 채번.
     *
     * @return 다음 감사 로그 ID
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG", source = "docs/sample/pkg_common_util.pkb:25")
    @LegacyNote("[EX-DBFUNC] [RW-PRIMARY] SEQ_AUDIT_LOG.NEXTVAL 비-CALLABLE selectOne 래핑 (UC-DDL-08 속성 확인 필요; 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수)")
    Long selectOneNextAuditLogId();
}
