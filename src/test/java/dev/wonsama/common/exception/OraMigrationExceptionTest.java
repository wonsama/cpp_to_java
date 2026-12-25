package dev.wonsama.common.exception;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

@LegacyRef(value = "PKG_SAMPLE.TEST_PROC", source = "sample.pkb:1")
class OraMigrationExceptionTest {

    @Test
    @LegacyNote("[EX-PERF] Annotation retention check")
    void annotationsAreReadableAtRuntime() throws NoSuchMethodException {
        LegacyRef classRef = OraMigrationExceptionTest.class.getAnnotation(LegacyRef.class);
        assertThat(classRef).isNotNull();
        assertThat(classRef.value()).isEqualTo("PKG_SAMPLE.TEST_PROC");
        assertThat(classRef.source()).isEqualTo("sample.pkb:1");

        Method method = OraMigrationExceptionTest.class.getDeclaredMethod("annotationsAreReadableAtRuntime");
        LegacyNote note = method.getAnnotation(LegacyNote.class);
        assertThat(note).isNotNull();
        assertThat(note.value()).startsWith("[EX-PERF]");
    }

    @Test
    void allOraExceptionsAreUncheckedAndPreserveMetadata() {
        RuntimeException cause = new IllegalStateException("root cause");

        OraNoDataFoundException noData = new OraNoDataFoundException("not found", "PKG_A.P_FIND", cause);
        assertThat(noData).isInstanceOf(RuntimeException.class).isInstanceOf(OraMigrationException.class);
        assertThat(noData.getSqlCode()).isEqualTo(OraNoDataFoundException.DEFAULT_SQL_CODE);
        assertThat(noData.getLegacyRef()).isEqualTo("PKG_A.P_FIND");
        assertThat(noData.getCause()).isSameAs(cause);

        assertThat(new OraTooManyRowsException("dup rows").getSqlCode()).isEqualTo(-1422);
        assertThat(new OraDupValOnIndexException("dup key").getSqlCode()).isEqualTo(-1);
        assertThat(new OraValueErrorException("val err").getSqlCode()).isEqualTo(-6502);
        assertThat(new OraInvalidNumberException("num err").getSqlCode()).isEqualTo(-1722);
        assertThat(new OraZeroDivideException("div zero").getSqlCode()).isEqualTo(-1476);
        assertThat(new OraInvalidCursorException("bad cur").getSqlCode()).isEqualTo(-1001);
        assertThat(new OraCursorAlreadyOpenException("open cur").getSqlCode()).isEqualTo(-6511);

        OraApplicationException appEx = new OraApplicationException(-20001, "custom", "PKG_B.P_CHECK");
        assertThat(appEx.getErrorCode()).isEqualTo(-20001);
        assertThat(appEx.getSqlCode()).isEqualTo(-20001);
        assertThat(appEx.getLegacyRef()).isEqualTo("PKG_B.P_CHECK");

        OraOthersException others = new OraOthersException("other", -999, "PKG_C.P_RUN", cause);
        assertThat(others.getSqlCode()).isEqualTo(-999);
        assertThat(others.getLegacyRef()).isEqualTo("PKG_C.P_RUN");
        assertThat(others.getCause()).isSameAs(cause);
    }
}
