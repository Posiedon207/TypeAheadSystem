package com.example.typeahead.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.jdbc.DataSourceBuilder;
import javax.sql.DataSource;
import java.net.Socket;

@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource() {
        boolean postgresAvailable = false;
        try (Socket socket = new Socket("localhost", 5432)) {
            postgresAvailable = true;
        } catch (Exception e) {
            // Postgres is not running or unreachable
        }

        if (postgresAvailable) {
            System.out.println(">>> [DataSource] PostgreSQL detected on localhost:5432. Configuring PostgreSQL Connection.");
            return DataSourceBuilder.create()
                    .driverClassName("org.postgresql.Driver")
                    .url("jdbc:postgresql://localhost:5432/searchdb")
                    .username("searchuser")
                    .password("searchpassword")
                    .build();
        } else {
            System.out.println(">>> [DataSource] PostgreSQL NOT detected. Falling back to In-Memory H2 Database (PostgreSQL mode).");
            return DataSourceBuilder.create()
                    .driverClassName("org.h2.Driver")
                    .url("jdbc:h2:mem:searchdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
                    .username("sa")
                    .password("")
                    .build();
        }
    }
}
