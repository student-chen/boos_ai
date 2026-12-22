package com.bossai.file.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import org.springframework.core.io.Resource;

public interface StorageAdapter {

    String provider();

    /** 校验 objectKey 合法性（禁止 ..、绝对路径、反斜杠、NUL） */
    static void validateKey(String objectKey) {
        if (objectKey == null || objectKey.trim().isEmpty() || objectKey.contains("..")
                || objectKey.startsWith("/") || objectKey.startsWith("\\")
                || objectKey.contains("\\") || objectKey.indexOf('\0') >= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法的文件路径");
        }
    }

    void checkKey(String objectKey);

    void put(String objectKey, byte[] data);

    boolean exists(String objectKey);

    long size(String objectKey);

    byte[] readHead(String objectKey, int max);

    Resource load(String objectKey);

    void delete(String objectKey);
}
