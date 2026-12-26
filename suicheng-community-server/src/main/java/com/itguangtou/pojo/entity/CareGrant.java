package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_care_grant")
public class CareGrant {
    private Long profileId;
    private Long delegateId;
    private String scopeName;
    private Boolean enabled;
}
