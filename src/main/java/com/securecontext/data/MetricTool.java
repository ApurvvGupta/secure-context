package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

public interface MetricTool {
    enum Unit { INR, COUNT, PERCENT }

    enum Metric {
        REVENUE("Sales", "Revenue", Unit.INR),
        CUSTOMERS("Sales", "Customer Growth", Unit.COUNT),
        TICKETS("Support", "Pending Tickets", Unit.COUNT),
        RESOLUTION("Support", "Resolution Rate", Unit.PERCENT),
        EXPENSES("Finance", "Operating Expenses", Unit.INR),
        SALARY("Finance", "Salary Budget", Unit.INR),
        HEADCOUNT("HR", "Employee Headcount", Unit.COUNT),
        ATTRITION("HR", "Employee Attrition", Unit.PERCENT),
        OPENINGS("HR", "Recruitment Pipeline", Unit.COUNT),
        CAPACITY("Operations", "Warehouse Capacity", Unit.PERCENT),
        FULFILMENT("Operations", "Order Fulfilment", Unit.PERCENT),
        LOGISTICS("Operations", "Logistics Cost", Unit.INR);

        public final String department;
        public final String title;
        public final Unit unit;

        Metric(String department, String title, Unit unit) {
            this.department = department;
            this.title = title;
            this.unit = unit;
        }
    }

    record Reading(YearMonth period, BigDecimal value) {}

    // Zero year or month means the latest matching period. Annual totals require their own source row.
    Optional<Reading> read(UserIdentity user, Metric metric, int year, int month, boolean annual);
}
