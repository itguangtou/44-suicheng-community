package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 房屋/住户类型枚举
 */
@Getter
@AllArgsConstructor
public enum HouseTypeEnum {

    OWNER(1, "业主"),
    FAMILY(2, "家属"),
    TENANT(3, "租户"),
    SHOP(4, "商铺");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String label;
}
