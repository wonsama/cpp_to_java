package dev.wonsama.mapper.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.settlement.SettleSummaryCond;
import dev.wonsama.dto.settlement.SettleSummaryRes;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * {@code TB_SETTLE_MST} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
@LegacyNote("[DDL-INFERRED] TB_SETTLE_MST Main Table Read Mapper (UC-DDL-07)")
public interface SettleMstReadMapper {

    /**
     * {@code SEQ_SETTLE_NO.NEXTVAL} 채번.
     *
     * @return 다음 정산번호 시퀀스 값
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:59-61")
    @LegacyNote("[EX-DBFUNC] [RW-PRIMARY] SEQ_SETTLE_NO.NEXTVAL 비-CALLABLE selectOne 래핑 (UC-DDL-08 속성 확인 필요; 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수)")
    Long selectOneNextSettleNo();

    /**
     * 기간별 일일 정산 요약 집계 조회.
     *
     * @param cond 조회 기간 조건
     * @return 일자별 정산 요약 목록
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
    List<SettleSummaryRes> selectListSettleSummary(SettleSummaryCond cond);
}
