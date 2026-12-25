package dev.wonsama.common.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis Mapper 스캔 설정.
 *
 * <p>모든 Mapper 인터페이스는 {@code dev.wonsama.mapper} 하위에 Main Table 단위로 배치한다.
 */
@Configuration
@MapperScan(basePackages = "dev.wonsama.mapper")
public class MyBatisConfig {
}
