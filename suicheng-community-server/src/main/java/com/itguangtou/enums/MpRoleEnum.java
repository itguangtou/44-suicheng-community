package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 小程序用户角色枚举（认证后直接更新该角色）
 */
@Getter
@AllArgsConstructor
public enum MpRoleEnum {

    GUEST(0, "guest", "未认证用户"),
    OWNER(1, "owner", "认证业主"),
    MERCHANT(2, "merchant", "入驻商家"),
    PROPERTY(3, "property", "物业人员");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String value;

    private final String label;
}
