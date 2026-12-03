package com.checkers.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenderDatabaseConfigTest {

    @Test
    void convertsRenderPostgresUrl() {
        assertEquals(
                "jdbc:postgresql://user:password@host/database?sslmode=require",
                RenderDatabaseConfig.toJdbcUrl(
                        "postgres://user:password@host/database?sslmode=require"
                )
        );
    }

    @Test
    void convertsPostgresqlUrl() {
        assertEquals(
                "jdbc:postgresql://host/database",
                RenderDatabaseConfig.toJdbcUrl("postgresql://host/database")
        );
    }

    @Test
    void preservesJdbcUrl() {
        String jdbcUrl = "jdbc:postgresql://host/database";
        assertEquals(jdbcUrl, RenderDatabaseConfig.toJdbcUrl(jdbcUrl));
    }
}
