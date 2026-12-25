package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.springframework.stereotype.Service;

/**
 * 레거시 Ping 함수 Leaf 2Lv Service (보류 후보).
 *
 * <p>내부 호출처가 0건이나 DML-Only 모드에서는 {@code .pks} 및 C++ 호출처가 미제공이므로
 * {@code [EX-DEAD]}로 단정하지 않고 유지하며 확인 필요 라벨을 부여한다.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING", source = "docs/sample/pkg_common_util.pkb:83-86")
@LegacyNote("확인 필요 (외부 호출 여부 미확정) — [EX-DEAD] 후보 / UC-EXT-01")
public class UnusedLegacyPingFunction {

    private static final String LEGACY_PONG = "LEGACY_PONG_9I";

    /**
     * 고정 응답 문자열({@code "LEGACY_PONG_9I"})을 반환한다.
     *
     * @return {@code "LEGACY_PONG_9I"}
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING", source = "docs/sample/pkg_common_util.pkb:83-86")
    @LegacyNote("확인 필요 (외부 호출 여부 미확정) — [EX-DEAD] 후보 / UC-EXT-01")
    public String unusedLegacyPing() {
        return LEGACY_PONG;
    }
}
