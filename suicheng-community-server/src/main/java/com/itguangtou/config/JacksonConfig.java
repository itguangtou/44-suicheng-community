package com.itguangtou.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Jackson 3 全局序列化配置
 * 解决雪花算法 19 位 Long ID 超出 JavaScript 安全整数范围（2^53 - 1）导致前端精度丢失的问题
 */
@Configuration
public class JacksonConfig {

    private static final long JS_MAX_SAFE_INTEGER = 9007199254740991L;

    @Bean
    public JacksonModule safeLongModule() {
        SimpleModule module = new SimpleModule("SafeLongModule");
        ValueSerializer<Long> safeLongSerializer = new ValueSerializer<>() {
            @Override
            public void serialize(Long value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
                if (value == null) {
                    gen.writeNull();
                } else if (value > JS_MAX_SAFE_INTEGER || value < -JS_MAX_SAFE_INTEGER) {
                    gen.writeString(value.toString());
                } else {
                    gen.writeNumber(value);
                }
            }
        };
        module.addSerializer(Long.class, safeLongSerializer);
        module.addSerializer(Long.TYPE, safeLongSerializer);
        return module;
    }
}
