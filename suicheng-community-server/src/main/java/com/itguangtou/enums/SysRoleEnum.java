package com.itguangtou.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * PC端物业岗位角色枚举
 */
@Getter
@AllArgsConstructor
public enum SysRoleEnum {

    MANAGER(1, "manager", "物业经理"),
    OPERATOR(2, "operator", "社区运营"),
    SERVICE(3, "service", "社区客服"),
    FINANCE(4, "finance", "财务结算"),
    REPAIR(5, "repair", "工程主管");

    @EnumValue
    private final Integer code;

    @JsonValue
    private final String value;

    private final String label;
}
