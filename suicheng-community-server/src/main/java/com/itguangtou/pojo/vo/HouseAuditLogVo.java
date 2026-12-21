package com.itguangtou.pojo.vo;

import com.itguangtou.enums.AuthStatusEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房屋认证审核流程流水视图 VO
 */
@Data
public class HouseAuditLogVo {

    private Long id;

    private Long memberId;

    private Long houseId;

    private Long userId;

    /**
     * 动作: SUBMIT/RESUBMIT/WITHDRAW/APPROVE/REJECT
     */
    private String action;

    private AuthStatusEnum fromStatus;

    private AuthStatusEnum toStatus;

    /**
     * 操作端: MP/PC
     */
    private String operatorType;

    private Long operatorId;

    private String operatorName;

    private String remark;

    private LocalDateTime createdAt;
}
