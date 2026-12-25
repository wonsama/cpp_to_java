package dev.wonsama.mapper.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderDtlInsertReq;
import dev.wonsama.dto.order.OrderDtlStatusUpdateReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_ORDER_DTL} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:182-188")
@LegacyNote("[DDL-INFERRED] TB_ORDER_DTL Main Table CUD Mapper (UC-DDL-06)")
public interface OrderDtlCudMapper {

    /**
     * {@code TB_ORDER_DTL} 주문 상세 단건 등록.
     *
     * @param req 주문 상세 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:182-188")
    int insertOrderDtl(OrderDtlInsertReq req);

    /**
     * {@code TB_ORDER_DTL} 주문 상세 상태 갱신.
     *
     * @param req 주문번호, 라인 순번, 변경 상태
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:141-144")
    int updateOrderDtlStatus(OrderDtlStatusUpdateReq req);
}
