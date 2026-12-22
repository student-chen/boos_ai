package com.bossai.auth.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class AdminInfoVO {
    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private List<String> roles = new ArrayList<>();
}
