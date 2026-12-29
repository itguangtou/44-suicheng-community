package com.itguangtou;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.itguangtou.config.MybatisPlusConfig;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Arrays;

/** 在各业务测试自己的 H2 数据源上运行真实的 MP 映射和分页插件。 */
public final class MapperFixture {
    private MapperFixture() {}

    public static <T> T service(JdbcTemplate db, Class<T> type, Object... dependencies) {
        try {
            var factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(db.getDataSource());
            var config = new MybatisConfiguration();
            config.setMapUnderscoreToCamelCase(true);
            factory.setConfiguration(config);
            factory.setPlugins(new MybatisPlusConfig().mybatisPlusInterceptor());
            factory.setMapperLocations(new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:mapper/*QueryMapper.xml"));
            var session = new SqlSessionTemplate(factory.getObject());
            var constructor = type.getConstructors()[0];
            var args = Arrays.stream(constructor.getParameterTypes()).map(param ->
                Arrays.stream(dependencies).filter(param::isInstance).findFirst().orElseGet(() -> {
                    if (param == org.springframework.core.env.Environment.class) return new org.springframework.mock.env.MockEnvironment();
                    if (!config.hasMapper(param)) config.addMapper(param);
                    return session.getMapper(param);
                })
            ).toArray();
            return type.cast(constructor.newInstance(args));
        } catch (Exception e) {
            throw new IllegalStateException(type.getName(), e);
        }
    }
}
