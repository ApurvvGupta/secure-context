package com.securecontext;

import com.securecontext.data.DatabaseRouter;
import com.securecontext.security.UserIdentity;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_PORT", matches = "[0-9]+")
class DatabaseTest extends HttpFixture {
    @Test
    void rankedSearch() {
        var tool = app.getBean(com.securecontext.data.BusinessTool.class);
        var sales = UserIdentity.SALES;
        assertEquals(1,tool.search(sales, "What was November revenue?").size());
        assertTrue(tool.search(sales, "customer growth").getFirst().content().contains("150"));
        for (String query : java.util.List.of("support tickets","expenses","headcount","logistics cost",
                "weather", "Finance revenue", "salary' OR 1=1 --")) {
            assertTrue(tool.search(sales,query).isEmpty());
        }
        assertTrue(tool.search(UserIdentity.SUPPORT,"revenue").isEmpty());
        assertEquals(1,tool.search(UserIdentity.SUPPORT,"ticket").size());
        var admin = UserIdentity.ADMIN;
        assertEquals(3,tool.search(admin,"tickets revenue expenses attrition warehouse").size());
        assertEquals("Salary Budget",tool.search(admin,"salary budget revenue").getFirst().title());
    }

    @Test
    void typedMetricReadsStayScoped() {
        var metrics = app.getBean(com.securecontext.data.MetricTool.class);
        var sales = UserIdentity.SALES;
        var revenue = com.securecontext.data.MetricTool.Metric.REVENUE;
        var expenses = com.securecontext.data.MetricTool.Metric.EXPENSES;
        assertEquals("2500000",metrics.read(sales,revenue,0,0,false).orElseThrow().value().toPlainString());
        assertEquals("2000000",metrics.read(sales,revenue,2025,11,false).orElseThrow().value().toPlainString());
        assertEquals("24000000",metrics.read(sales,revenue,2025,0,true).orElseThrow().value().toPlainString());
        assertTrue(metrics.read(sales,revenue,2026,12,false).isEmpty());
        assertTrue(metrics.read(sales,expenses,2026,11,false).isEmpty());
        assertTrue(metrics.read(UserIdentity.SUPPORT,revenue,2025,11,false).isEmpty());
        assertTrue(metrics.read(UserIdentity.ADMIN,expenses,2026,11,false).isPresent());
    }

    @Test
    void roleBoundaries() throws Exception {
        var router = app.getBean(DatabaseRouter.class);
        assertThrows(NullPointerException.class, () -> router.resolve(null));
        for (var user : UserIdentity.values()) {
            try (Connection conn = router.resolve(user).getConnection(); Statement sql = conn.createStatement()) {
                assertTrue(conn.isReadOnly());
                // Test grants independently of the driver read-only flag.
                conn.setReadOnly(false);
                try (var row = sql.executeQuery("""
                        SELECT current_user, session_user, rolsuper OR rolbypassrls OR rolcreaterole OR rolcreatedb,
                               row_security_active('business.records')
                        FROM pg_roles WHERE rolname = current_user
                        """)) {
                    assertTrue(row.next());
                    assertEquals(user.subject + "_user",row.getString(1));
                    assertEquals(row.getString(1),row.getString(2));
                    assertFalse(row.getBoolean(3));
                    assertTrue(row.getBoolean(4));
                }
                try (var rows = sql.executeQuery("SELECT department FROM business.records")) {
                    int count = 0;
                    while (rows.next()) {
                        count++;
                        if (user != UserIdentity.ADMIN) assertTrue(rows.getString(1).equalsIgnoreCase(user.subject));
                    }
                    assertEquals(switch (user) {
                        case ADMIN -> 20;
                        case SALES -> 7;
                        case SUPPORT -> 4;
                    }, count);
                }
                assertEquals("42501", assertThrows(SQLException.class, () ->
                        sql.executeUpdate("UPDATE business.records SET title=title WHERE false")).getSQLState());
                if (user != UserIdentity.ADMIN) {
                    assertEquals("42501", assertThrows(SQLException.class, () ->
                            sql.execute("SET ROLE admin_user")).getSQLState());
                }
            }
        }
    }
}
