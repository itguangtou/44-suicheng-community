package com.itguangtou.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一响应状态码枚举
 */
@Getter
@AllArgsConstructor
public enum ResultCodeEnum {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "暂无访问权限"),
    NOT_FOUND(404, "请求资源不存在"),
    SYSTEM_ERROR(500, "系统内部异常");

    private final Integer code;

    @JsonValue
    private final String msg;
}
