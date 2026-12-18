package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 申请人与房屋关系枚举
 */
@Getter
@AllArgsConstructor
public enum HouseRelationEnum {

    SELF(1, "本人"),
    SPOUSE(2, "配偶"),
    CHILD(3, "子女"),
    TENANT(4, "租户"),
    GUARDIAN(5, "监护家属");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String label;
}
