package com.itguangtou.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@TableName("tb_care_profile")
public class CareProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long communityId;
    private Long userId;
    private Long houseId;
    private String name;
    private LocalDate birth;
    private String ability;
    private String emergencyName;
    private String emergencyPhone;
    private Integer monthLimit;
    private Integer visitLimit;
    private LocalDate benefitUntil;
    private Boolean collectHealth;
    private Boolean shareHealth;
}
