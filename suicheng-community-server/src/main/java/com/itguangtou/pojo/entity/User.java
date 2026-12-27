package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序统一用户实体类（对应 tb_user）
 */
@Data
@TableName("tb_user")
public class User {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属小区ID（预留多小区扩展）
     */
    private Long communityId;

    /**
     * 所属小区名称
     */
    private String communityName;

    /**
     * 微信小程序openid
     */
    private String openid;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 头像地址
     */
    private String avatarUrl;

    /**
     * 实名姓名
     */
    private String realName;

    /**
     * 身份证号
     */
    private String idCard;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 默认联系/收货地址
     */
    private String address;

    /**
     * 是否已同意用户协议与隐私条款: 0-否 1-是
     */
    private Boolean agreedTerms;

    /**
     * 同意条款时间
     */
    private LocalDateTime agreedTermsAt;

    /**
     * 小程序角色（认证后直接修改此角色）
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private MpRoleEnum role;

    /**
     * 是否已完成身份或房屋认证
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Boolean verified;

    /**
     * 当前主房屋ID
     */
    private Long currentHouseId;

    /**
     * 社区积分
     */
    private Integer points;

    /**
     * 账号状态
     */
    private EnableStatusEnum status;

    /**
     * 逻辑删除标识
     */
    @TableLogic
    private Integer deleted;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
