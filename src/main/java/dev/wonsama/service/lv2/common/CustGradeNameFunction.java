package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * 고객 등급명 매핑 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code FN_GET_CUST_GRADE_NAME}의 {@code DECODE} 매핑 로직을 Java로 이관하였다.
 */
@Service
@LegacyRef(value = "FN_GET_CUST_GRADE_NAME", source = "docs/sample/fn_get_cust_grade_name.sql:1-16")
@LegacyNote("[EX-DBFUNC] SQL 내 DB 함수 호출(CALLABLE 금지) 대신 Java 2Lv 매핑 유틸로 이관 (OrderMstReadMapper.xml 인라인 DECODE와 병행)")
public class CustGradeNameFunction {

    /**
     * 고객 등급 코드를 표시 등급명으로 변환한다.
     *
     * <p>{@code null} 또는 공백 문자열은 Oracle {@code NVL(TRIM(p_cust_grade), 'BRONZE')} 규칙에 따라
     * {@code "Bronze Member"}로 변환된다.
     *
     * @param custGrade 고객 등급 코드 ({@code VIP}, {@code GOLD}, {@code SILVER}, {@code BRONZE})
     * @return 등급 표시명 (미정의 등급은 {@code "Unknown Grade"})
     */
    @LegacyRef(value = "FN_GET_CUST_GRADE_NAME", source = "docs/sample/fn_get_cust_grade_name.sql:1-16")
    @LegacyNote("[EX-DBFUNC] Oracle DECODE(UPPER(NVL(TRIM(p_cust_grade), 'BRONZE')), ...) 동등 구현")
    public String getCustGradeName(String custGrade) {
        String trimmed = custGrade == null ? "" : custGrade.trim();
        String key = trimmed.isEmpty() ? "BRONZE" : trimmed.toUpperCase(Locale.ROOT);

        switch (key) {
            case "VIP":
                return "VIP Customer";
            case "GOLD":
                return "Gold Member";
            case "SILVER":
                return "Silver Member";
            case "BRONZE":
                return "Bronze Member";
            default:
                return "Unknown Grade";
        }
    }
}
