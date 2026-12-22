package com.bossai.im.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class BlockRow {
    private Long id;
    private Long blockedUserId;
    private String nickname;
    private String avatar;
    private OffsetDateTime createdAt;
}
