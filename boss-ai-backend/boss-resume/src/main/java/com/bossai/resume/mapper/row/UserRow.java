package com.bossai.resume.mapper.row;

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
    private OffsetDateTime lastActiveAt;
    private Integer status;
}
