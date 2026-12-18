package com.securecontext.data;

import com.securecontext.security.UserIdentity;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;

@Component
public class DatabaseRouter {

    private final DataSource sales;
    private final DataSource support;
    private final DataSource admin;

    public DatabaseRouter(
            @Qualifier("salesDataSource") DataSource sales,
            @Qualifier("supportDataSource") DataSource support,
            @Qualifier("adminDataSource") DataSource admin) {
        this.sales = sales;
        this.support = support;
        this.admin = admin;
    }

    public DataSource resolve(UserIdentity identity) {
        return switch (identity) {
            case SALES -> sales;
            case SUPPORT -> support;
            case ADMIN -> admin;
        };
    }
}