package com.itguangtou.mapper.demo;

import com.itguangtou.demo.DemoContext;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.SQLException;

/** 演示服务独占连接池。请求未选中批次时只能访问控制库，后者没有业务表。 */
@Component("dataSource")
@Profile("demo & dev & !prod")
public final class DemoDataSource extends AbstractDataSource implements AutoCloseable {
    static final String CONTROL = "sc_demo_control";
    private final HikariDataSource pool;

    public DemoDataSource(@Value("${SC_DEMO_DATABASE}") String url, @Value("${SC_DEMO_DB_USER}") String user,
                          @Value("${SC_DEMO_DB_PASSWORD}") String password) throws SQLException {
        if (!url.matches("jdbc:mysql://[a-zA-Z0-9.-]+:[0-9]+/sc_demo_control") ||
                !"sc_demo".equals(user) || password.isBlank())
            throw new IllegalArgumentException("请配置专用演示库和账号");
        var cfg=new HikariConfig();
        cfg.setJdbcUrl(url+"?characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true");
        cfg.setUsername(user);
        cfg.setPassword(password);
        cfg.setCatalog(CONTROL);
        cfg.setMaximumPoolSize(12);
        cfg.setMinimumIdle(1);
        pool=new HikariDataSource(cfg);
        try(var c=pool.getConnection()){
            if (!CONTROL.equals(c.getCatalog())) throw new SQLException("请检查演示数据库");
        }
    }
    HikariDataSource control() { return pool; }
    @Override public Connection getConnection() throws SQLException {
        var c=pool.getConnection();
        try {
            String scope=DemoContext.catalog();
            c.setCatalog(scope==null?CONTROL:scope);
            return c;
        } catch (SQLException e) { c.close(); throw e; }
    }
    @Override public Connection getConnection(String user,String password) throws SQLException {
        throw new SQLException("演示池禁止更换账户");
    }
    @Override public void close(){ pool.close(); }
}
