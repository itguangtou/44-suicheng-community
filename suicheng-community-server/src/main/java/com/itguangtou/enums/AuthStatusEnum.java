package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 房屋及业主认证状态枚举
 */
@Getter
@AllArgsConstructor
public enum AuthStatusEnum {

    UNVERIFIED(0, "unverified", "未认证"),
    PENDING(1, "pending", "待审核"),
    APPROVED(2, "approved", "已通过"),
    REJECTED(3, "rejected", "已驳回");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String value;

    private final String label;
}
