package com.itguangtou.pojo.vo;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.enums.MpRoleEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序用户信息视图VO
 */
@Data
public class UserVo {
    private String staffRole;
    private String staffLabel;
    private java.util.List<String> staffPermissions;
    private WorkerIdentity repairWorker;
    private CareIdentity careStaff;

    public record WorkerIdentity(String id, String name, String skill) {}
    public record CareIdentity(String id, String name, String serviceScope, String skills, String shopName) {}

    /**
     * 用户ID
     */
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
     * 脱敏身份证号
     */
    private String idCardMasked;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 默认联系/收货地址
     */
    private String address;

    /**
     * 是否已同意条款
     */
    private Boolean agreedTerms;

    /**
     * 小程序当前角色（guest/owner/merchant/property）
     */
    private MpRoleEnum role;

    /**
     * 角色中文名称
     */
    private String roleLabel;

    /**
     * 是否已完成身份或房屋认证
     */
    private Boolean verified;

    /**
     * 是否已完成强制资料补全（条款+实名+身份证+电话+地址）
     */
    private Boolean profileCompleted;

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
     * 创建时间
     */
    private LocalDateTime createdAt;
}
