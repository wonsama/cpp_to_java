package dev.wonsama.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * AS-IS Oracle PL/SQL 원본 패키지·프로시저/함수 추적 어노테이션.
 *
 * <p>예: {@code @LegacyRef("PKG_ORDER.PROC_CREATE_ORDER")}
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface LegacyRef {

    /**
     * AS-IS 원본 식별자 (예: {@code "PKG_NAME.PROC_NAME"}).
     */
    String value();

    /**
     * 원본 파일/라인 또는 C++ 호출처 위치 (선택).
     */
    String source() default "";
}
