package com.bossai.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_company_member")
public class CompanyMemberEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long companyId;
    private Long userId;
    private Integer memberRole;
    private Integer status;
    private OffsetDateTime joinedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
