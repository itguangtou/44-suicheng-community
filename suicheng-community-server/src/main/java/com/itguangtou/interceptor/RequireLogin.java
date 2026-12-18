package com.itguangtou.interceptor;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 登录态校验注解，可指定允许的端类型（MP 或 PC）
 */
@Documented
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireLogin {

    /**
     * 限制端类型: MP-仅小程序用户, PC-仅PC后台员工, 空字符串不限制
     */
    String userType() default "";
}
