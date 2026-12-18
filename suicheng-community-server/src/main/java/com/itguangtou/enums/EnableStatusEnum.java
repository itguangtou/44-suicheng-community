package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 通用启用状态枚举
 */
@Getter
@AllArgsConstructor
public enum EnableStatusEnum {

    DISABLED(0, "disabled", "停用"),
    ENABLED(1, "enabled", "启用");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String value;

    private final String label;
}
