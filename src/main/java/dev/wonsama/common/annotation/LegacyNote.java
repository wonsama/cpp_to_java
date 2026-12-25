package dev.wonsama.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@code CALLABLE} 예외 라벨({@code [EX-*]}) 및 전환 메모 어노테이션.
 *
 * <p>예: {@code @LegacyNote("[EX-PERF] 대용량 커서 루프 → ExecutorType.BATCH 검토 대상")}
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.FIELD})
public @interface LegacyNote {

    /**
     * 예외 라벨 및 전환/대체안 메모.
     */
    String value();
}
