package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_care_staff")
public class CareStaff {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long shopId;
    private String workDays;
    private Integer startHour;
    private Integer endHour;
    private String name;
    private String gender;
    private String phone;
    private String serviceScope;
    private String skills;
    private String qualification;
    private Boolean enabled;
    private Long userId;
    private Long boundBy;
    private LocalDateTime boundAt;
}
