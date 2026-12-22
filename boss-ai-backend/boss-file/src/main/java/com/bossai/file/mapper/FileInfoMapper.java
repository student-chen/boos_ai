package com.bossai.file.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.Map;

public interface FileInfoMapper {

    Long insertFile(@Param("fileKey") String fileKey, @Param("fileName") String fileName,
                    @Param("fileExt") String fileExt, @Param("mimeType") String mimeType,
                    @Param("sizeBytes") long sizeBytes, @Param("bizType") String bizType,
                    @Param("bucket") String bucket, @Param("ownerId") Long ownerId,
                    @Param("url") String url);

    Map<String, Object> selectById(@Param("id") Long id);

    Map<String, Object> selectByKey(@Param("fileKey") String fileKey);

    int markDeleted(@Param("id") Long id);
}
