package dev.wonsama.common.config;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 로컬 Docker Oracle 접속 및 MyBatis 기본 동작 스모크 테스트.
 *
 * <p>실행 예 (비밀번호는 {@code .env}에서 로드):
 * <pre>{@code
 * export JAVA_HOME="$(/usr/libexec/java_home -v 11)"
 * set -a && source .env && set +a
 * RUN_DB_SMOKE_TEST=true ./mvnw test -Plocal -Dtest=OracleSmokeTest
 * }</pre>
 */
@SpringBootTest
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "RUN_DB_SMOKE_TEST", matches = "true")
class OracleSmokeTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private SqlSessionFactory sqlSessionFactory;

    @Test
    void jdbcConnectionAndVersionCheck() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            assertThat(conn.isValid(5)).isTrue();
            DatabaseMetaData meta = conn.getMetaData();
            System.out.println("[SMOKE] DB Product   : " + meta.getDatabaseProductName());
            System.out.println("[SMOKE] DB Version   : " + meta.getDatabaseProductVersion().replace('\n', ' '));
            System.out.println("[SMOKE] JDBC Driver  : " + meta.getDriverName() + " " + meta.getDriverVersion());
            System.out.println("[SMOKE] Connected DB : " + meta.getUserName());

            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT 1, TO_CHAR(SYSDATE, 'YYYY-MM-DD HH24:MI:SS'), USER FROM DUAL");
                 ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1)).isEqualTo(1);
                System.out.println("[SMOKE] SYSDATE      : " + rs.getString(2));
                System.out.println("[SMOKE] SESSION USER : " + rs.getString(3));
            }
        }
    }

    @Test
    void mybatisNullBindingAndOracle9iCompatibleSqlCheck() {
        Configuration config = sqlSessionFactory.getConfiguration();
        String namespace = "dev.wonsama.smoke.SmokeMapper";
        if (!config.hasStatement(namespace + ".selectOneSmokeNullCheck")) {
            String xml = ""
                    + "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<!DOCTYPE mapper PUBLIC \"-//mybatis.org//DTD Mapper 3.0//EN\" "
                    + "\"http://mybatis.org/dtd/mybatis-3-mapper.dtd\">\n"
                    + "<mapper namespace=\"" + namespace + "\">\n"
                    + "  <select id=\"selectOneSmokeNullCheck\" parameterType=\"map\" resultType=\"map\">\n"
                    + "    SELECT\n"
                    + "      NVL(#{textVal, jdbcType=VARCHAR}, 'NULL_OK') AS \"textResult\",\n"
                    + "      NVL(#{numVal, jdbcType=NUMERIC}, -1) AS \"numResult\",\n"
                    + "      NVL(#{emptyStr, jdbcType=VARCHAR}, 'EMPTY_IS_NULL') AS \"emptyResult\",\n"
                    + "      TO_CHAR(#{tsVal, jdbcType=TIMESTAMP}, 'YYYY-MM-DD HH24:MI:SS') AS \"tsResult\"\n"
                    + "    FROM DUAL\n"
                    + "  </select>\n"
                    + "</mapper>\n";
            new XMLMapperBuilder(
                    new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                    config,
                    "smoke/SmokeMapper.xml",
                    config.getSqlFragments()
            ).parse();
        }

        try (SqlSession session = sqlSessionFactory.openSession()) {
            Map<String, Object> params = new HashMap<>();
            params.put("textVal", null);
            params.put("numVal", null);
            params.put("emptyStr", "");
            params.put("tsVal", null);

            Map<String, Object> result = session.selectOne(namespace + ".selectOneSmokeNullCheck", params);
            assertThat(result).isNotNull();
            assertThat(result.get("textResult")).isEqualTo("NULL_OK");
            assertThat(((Number) result.get("numResult")).intValue()).isEqualTo(-1);
            assertThat(result.get("emptyResult")).isEqualTo("EMPTY_IS_NULL");
            assertThat(result.get("tsResult")).isNull();
            System.out.println("[SMOKE] MyBatis NULL/jdbcType check : " + result);
        }
    }

    @Test
    void mybatisAnnotationSelectOneFromDual() {
        Configuration config = sqlSessionFactory.getConfiguration();
        if (!config.hasMapper(DualCheckMapper.class)) {
            config.addMapper(DualCheckMapper.class);
        }
        try (SqlSession session = sqlSessionFactory.openSession()) {
            DualCheckMapper mapper = session.getMapper(DualCheckMapper.class);
            assertThat(mapper.selectOneEcho("ORACLE_9I_READY")).isEqualTo("ORACLE_9I_READY");
            assertThat(mapper.selectOneRowCount()).isEqualTo(1);
        }
    }

    interface DualCheckMapper {
        @Select("SELECT #{value, jdbcType=VARCHAR} FROM DUAL")
        String selectOneEcho(@Param("value") String value);

        @Select("SELECT COUNT(1) FROM DUAL WHERE ROWNUM = 1")
        Integer selectOneRowCount();
    }
}
