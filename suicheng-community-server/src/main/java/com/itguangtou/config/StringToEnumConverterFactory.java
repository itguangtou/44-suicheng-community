package com.itguangtou.config;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Objects;

/**
 * Spring MVC GET 查询参数枚举转换器（按 @JsonValue / @EnumValue / 枚举名匹配）
 */
public class StringToEnumConverterFactory implements ConverterFactory<String, Enum<?>> {

    @Override
    public <T extends Enum<?>> Converter<String, T> getConverter(Class<T> targetType) {
        return new StringToEnumConverter<>(targetType);
    }

    private static final class StringToEnumConverter<T extends Enum<?>> implements Converter<String, T> {

        private final Class<T> enumType;

        private StringToEnumConverter(Class<T> enumType) {
            this.enumType = enumType;
        }

        @Override
        public T convert(String source) {
            if (StrUtil.isBlank(source)) {
                return null;
            }
            String value = source.trim();
            T[] constants = enumType.getEnumConstants();
            if (constants == null) {
                return null;
            }
            Field jsonField = findAnnotatedField(enumType, JsonValue.class);
            Field enumField = findAnnotatedField(enumType, EnumValue.class);
            for (T constant : constants) {
                if (matchField(constant, jsonField, value)
                        || matchField(constant, enumField, value)
                        || constant.name().equalsIgnoreCase(value)) {
                    return constant;
                }
            }
            throw new IllegalArgumentException("无法将参数 [" + source + "] 转换为枚举 " + enumType.getSimpleName());
        }

        private static Field findAnnotatedField(Class<?> type, Class<? extends Annotation> anno) {
            for (Field field : type.getDeclaredFields()) {
                if (field.isAnnotationPresent(anno)) {
                    field.setAccessible(true);
                    return field;
                }
            }
            return null;
        }

        private static boolean matchField(Object target, Field field, String expected) {
            if (field == null) {
                return false;
            }
            try {
                Object actual = field.get(target);
                return actual != null && Objects.equals(String.valueOf(actual), expected);
            } catch (IllegalAccessException e) {
                return false;
            }
        }
    }
}
