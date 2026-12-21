package com.jiayuan.modules.research.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * Optional connection to the MySQL database used by Yak Data Platform.
 *
 * <p>Configure it with JY_DATASOURCE_URL, JY_DATASOURCE_USERNAME,
 * JY_DATASOURCE_PASSWORD and optionally JY_DATASOURCE_DRIVER_CLASS_NAME.</p>
 */
@Configuration
public class YakDataPlatformDataSourceConfig {

    @Bean(name = "jyDataPlatformDataSource")
    @ConditionalOnProperty(prefix = "jy.datasource", name = "url")
    public HikariDataSource jyDataPlatformDataSource(
            @Value("${jy.datasource.url}") String url,
            @Value("${jy.datasource.username}") String username,
            @Value("${jy.datasource.password}") String password,
            @Value("${jy.datasource.driver-class-name:com.mysql.cj.jdbc.Driver}") String driverClassName
    ) {
        return DataSourceBuilder.create()
                .type(HikariDataSource.class)
                .driverClassName(driverClassName)
                .url(url)
                .username(username)
                .password(password)
                .build();
    }

    @Bean(name = "jyDataPlatformJdbcTemplate")
    @ConditionalOnProperty(prefix = "jy.datasource", name = "url")
    public JdbcTemplate jyDataPlatformJdbcTemplate(
            @Qualifier("jyDataPlatformDataSource") DataSource jyDataPlatformDataSource
    ) {
        return new JdbcTemplate(jyDataPlatformDataSource);
    }
}
