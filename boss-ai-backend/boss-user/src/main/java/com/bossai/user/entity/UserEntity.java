package com.bossai.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_user")
public class UserEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String userNo;
    private String phoneCipher;
    private String phoneHash;
    private String password;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private String realNameCipher;
    private String idCardCipher;
    private String idCardHash;
    private Integer realNameStatus;
    private OffsetDateTime cancelApplyAt;
    private OffsetDateTime cancelEffectiveAt;
    private Integer status;
    private OffsetDateTime banUntil;
    private String registerChannel;
    private String registerIp;
    private OffsetDateTime lastLoginAt;
    private String lastLoginIp;
    private OffsetDateTime lastActiveAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
