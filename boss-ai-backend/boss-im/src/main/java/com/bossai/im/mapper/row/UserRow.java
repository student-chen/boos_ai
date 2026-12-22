package com.bossai.im.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class UserRow {
    private Long id;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private String realNameCipher;
    private String phoneCipher;
    private Integer status;
    private OffsetDateTime banUntil;
    private OffsetDateTime lastActiveAt;
    private OffsetDateTime lastLoginAt;
}
