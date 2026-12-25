package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraOthersException;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 주문번호 채번/포맷팅 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code FN_FORMAT_ORDER_NO}의 {@code SEQ_ORDER_NO.NEXTVAL} 조회는
 * {@link OrderMstSelect#selectOneNextOrderNo()} (1Lv 비-CALLABLE 래핑)를 통해 수행한다.
 */
@Service
@LegacyRef(value = "FN_FORMAT_ORDER_NO", source = "docs/sample/fn_format_order_no.sql:1-18")
@LegacyNote("[EX-DBFUNC] [DDL-INFERRED] SEQ_ORDER_NO.NEXTVAL은 1Lv OrderMstSelect.selectOneNextOrderNo()로 래핑. 시퀀스 속성 및 6자리 LPAD 초과 시 동작 확인 필요 (UC-DDL-08)")
public class FormatOrderNoFunction {

    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String ORDER_PREFIX = "ORD";

    private final OrderMstSelect orderMstSelect;

    public FormatOrderNoFunction(OrderMstSelect orderMstSelect) {
        this.orderMstSelect = orderMstSelect;
    }

    /**
     * 주문일자 접두사와 시퀀스 값을 조합해 주문번호를 생성한다.
     *
     * <p>주문일자가 {@code null}이거나 공백 제거 후 길이가 8자가 아니면 현재 일자({@code yyyyMMdd})를 사용한다.
     *
     * @param orderDate 주문일자 ({@code YYYYMMDD})
     * @return {@code "ORD" + yyyyMMdd + 6자리 0-패딩 시퀀스}
     */
    @LegacyRef(value = "FN_FORMAT_ORDER_NO", source = "docs/sample/fn_format_order_no.sql:1-18")
    @LegacyNote("[EX-DBFUNC] 'ORD' || v_prefix || LPAD(TO_CHAR(v_seq), 6, '0') — 6자리 초과 시 절삭 방지를 위해 %06d 사용 (UC-DDL-08 확인 필요)")
    public String formatOrderNo(String orderDate) {
        String trimmed = orderDate == null ? "" : orderDate.trim();
        String datePrefix = (trimmed.length() == 8) ? trimmed : LocalDate.now().format(YYYYMMDD);

        Long seq = orderMstSelect.selectOneNextOrderNo();
        if (seq == null) {
            throw new OraOthersException("SEQ_ORDER_NO.NEXTVAL returned null", null, "FN_FORMAT_ORDER_NO", null);
        }

        return ORDER_PREFIX + datePrefix + String.format("%06d", seq);
    }
}
