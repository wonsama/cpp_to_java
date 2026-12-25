package dev.wonsama.mapper.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.settlement.SettleMstSaveReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_SETTLE_MST} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:3-93")
@LegacyNote("[DDL-INFERRED] TB_SETTLE_MST Main Table CUD Mapper (UC-DDL-07)")
public interface SettleMstCudMapper {

    /**
     * {@code TB_SETTLE_MST} 기존 정산 행 갱신.
     *
     * @param req 정산 갱신 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:46-55")
    @LegacyNote("[EX-PERF] FORALL UPDATE 대체 단건/청크 갱신")
    int updateSettleMst(SettleMstSaveReq req);

    /**
     * {@code TB_SETTLE_MST} 신규 정산 행 등록.
     *
     * @param req 정산 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:63-70")
    @LegacyNote("[EX-PERF] BULK_ROWCOUNT=0 INSERT 대체 단건/청크 등록")
    int insertSettleMst(SettleMstSaveReq req);

    /**
     * {@code TB_SETTLE_MST} Oracle 9i 호환 Upsert ({@code MERGE}).
     *
     * @param req 정산 병합 요청 ({@code settleNo} 사전 채번 필수)
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:46-70")
    @LegacyNote("[EX-PERF] Oracle 9i MERGE 호환 (WHEN MATCHED/NOT MATCHED 양쪽 절 필수, DELETE WHERE 및 MERGE 내 시퀀스 미사용)")
    int mergeSettleMst(SettleMstSaveReq req);
}
