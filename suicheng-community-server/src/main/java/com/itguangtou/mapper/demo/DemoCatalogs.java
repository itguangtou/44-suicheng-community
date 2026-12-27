package com.itguangtou.mapper.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.util.*;

@Component
@Profile("demo & dev & !prod")
public class DemoCatalogs {
    private final DemoDataSource db;
    private final Path sql;
    private final JdbcTemplate control;
    public DemoCatalogs(DemoDataSource db, @Value("${SC_DEMO_SQL}") String sql) throws Exception {
        this.db=db;
        this.sql=Path.of(sql);
        control=new JdbcTemplate(db.control());
        try (var c=db.control().getConnection()) { resource(c,"control"); }
    }
    public JdbcTemplate directory(){ return control; }
    private void resource(Connection c,String name) {
        ScriptUtils.executeSqlScript(c,new EncodedResource(new ClassPathResource("demo/"+name+".sql"),StandardCharsets.UTF_8));
    }
    private void script(Connection c,Path file,String name) throws Exception {
        String text=Files.readString(file);
        // 01 和 02 原本会选择开发库，演示环境只允许执行新建库的表结构部分。
        if(file.getFileName().toString().matches("0[12]_.*")){
            int start=text.indexOf("USE `suicheng_community`;");
            if(start<0)throw new IllegalStateException("请核对初始化脚本");
            text=text.substring(start+"USE `suicheng_community`;".length());
        }
        text=text.replace("DATABASE()='suicheng_community'","DATABASE()='"+name+"'");
        if(!name.equals(c.getCatalog()) || text.contains("suicheng_community") ||
                java.util.regex.Pattern.compile("(?im)^\\s*(USE\\s|(?:DROP|CREATE)\\s+DATABASE\\s)").matcher(text).find())
            throw new IllegalArgumentException("禁止跨库执行脚本 "+file.getFileName());
        ScriptUtils.executeSqlScript(c,new EncodedResource(
                new ByteArrayResource(text.getBytes(StandardCharsets.UTF_8),file.getFileName().toString()),StandardCharsets.UTF_8));
    }
    public String create() throws Exception {
        String name="sc_demo_b"+UUID.randomUUID().toString().replace("-","");
        try(var c=db.control().getConnection();var statement=c.createStatement()){
            statement.execute("CREATE DATABASE "+name+" CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            c.setCatalog(name);
            if(!name.equals(c.getCatalog()))throw new IllegalStateException("演示库选择失败");
            try(var files=Files.list(sql)){
                var schema=files.filter(f->f.getFileName().toString().matches("(0[1-9]|1[0-5]|1[7-9]|2[0-3])_.*\\.sql")).sorted().toList();
                if(schema.size()!=22) throw new IllegalStateException("缺少演示建表脚本");
                for(var file:schema)script(c,file,name);
            }
            resource(c,"owner");
            script(c,sql.resolve("local/demo.sql"),name);
            script(c,sql.resolve("local/services_19.sql"),name);
            resource(c,"roles");
            return name;
        } catch(Exception e) {
            throw new IllegalStateException("初始化演示库失败，请核对演示脚本和独立库授权",e);
        }
    }
    public long records(String catalog){
        if(!catalog.matches("sc_demo_b[0-9a-f]{32}"))throw new IllegalArgumentException();
        var tables=control.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema=?",String.class,catalog);
        return tables.stream().filter(name->name.matches("tb_[a-z0-9_]+"))
                .mapToLong(name->control.queryForObject("SELECT COUNT(*) FROM "+catalog+"."+name,Long.class)).sum();
    }
}
