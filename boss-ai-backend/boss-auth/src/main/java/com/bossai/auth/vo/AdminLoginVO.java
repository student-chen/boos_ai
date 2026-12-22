package com.bossai.auth.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AdminLoginVO {
    private String accessToken;
    private String refreshToken;
    private long expiresIn;
    private String tokenType = "Bearer";
    private AdminInfoVO admin;
    private List<String> perms = new ArrayList<>();
    private List<MenuVO> menus = new ArrayList<>();
}
