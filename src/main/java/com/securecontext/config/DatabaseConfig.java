package com.securecontext.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class DatabaseConfig {

    private final int port;

    public DatabaseConfig(Environment env) {
        this.port = env.getProperty("DB_PORT", Integer.class, 5432);
    }

    private HikariDataSource createPool(String username, String password) {
        HikariConfig config = new HikariConfig();

        config.setJdbcUrl("jdbc:postgresql://127.0.0.1:" + port + "/secure_context?connectTimeout=3&socketTimeout=5");
        config.setUsername(username);
        config.setPassword(password);
        config.setInitializationFailTimeout(-1);
        config.setConnectionTimeout(3000);
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(0);
        config.setReadOnly(true);
        config.setPoolName(username);

        return new HikariDataSource(config);
    }

    @Bean(destroyMethod = "close")
    public HikariDataSource salesDataSource(Environment env) {
        return createPool("sales_user",
                env.getRequiredProperty("DB_SALES_PASSWORD"));
    }

    @Bean(destroyMethod = "close")
    public HikariDataSource supportDataSource(Environment env) {
        return createPool("support_user",
                env.getRequiredProperty("DB_SUPPORT_PASSWORD"));
    }

    @Bean(destroyMethod = "close")
    public HikariDataSource adminDataSource(Environment env) {
        return createPool("admin_user",
                env.getRequiredProperty("DB_ADMIN_PASSWORD"));
    }
}
