package dev.wonsama.mapper.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderDtlRes;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * {@code TB_ORDER_DTL} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:120-125")
@LegacyNote("[DDL-INFERRED] TB_ORDER_DTL Main Table Read Mapper (UC-DDL-06)")
public interface OrderDtlReadMapper {

    /**
     * 주문번호 기준 {@code 'ACTIVE'} 상태 상세 라인 목록 조회 ({@code LINE_SEQ} 오름차순).
     *
     * @param orderNo 주문번호
     * @return 활성 주문 상세 목록
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:120-125")
    List<OrderDtlRes> selectListActiveOrderDtls(@Param("orderNo") String orderNo);
}
