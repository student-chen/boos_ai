package com.bossai.application.mapper.row;

import lombok.Data;

@Data
public class UserRow {
    private Long id;
    private String nickname;
    private String avatar;
    private Integer gender;
    private Integer birthYear;
    private String realNameCipher;
    private String phoneCipher;
}
