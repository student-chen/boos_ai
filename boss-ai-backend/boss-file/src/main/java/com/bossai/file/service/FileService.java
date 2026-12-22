package com.bossai.file.service;

import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.security.CryptoService;
import com.bossai.common.web.UserContext;
import com.bossai.file.dto.PresignConfirmRequest;
import com.bossai.file.dto.PresignUploadRequest;
import com.bossai.file.mapper.FileInfoMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class FileService {

    private static final String PRESIGN_PREFIX = "boss:file:presign:";
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    private final FileInfoMapper fileInfoMapper;
    private final StorageAdapter storage;
    private final CacheStore cacheStore;
    private final CryptoService cryptoService;
    private final ObjectMapper objectMapper;

    @Value("${boss.file.public-base-url:http://127.0.0.1:8080}")
    private String publicBaseUrl;
    @Value("${boss.file.url-expire-seconds:300}")
    private int urlExpireSeconds;
    @Value("${boss.file.presign-expire-seconds:900}")
    private int presignExpireSeconds;

    // ---------------- upload ----------------

    public Map<String, Object> upload(MultipartFile file, String bizType) {
        Long userId = UserContext.requireUserId();
        FileBizTypes.Spec spec = requireSpec(bizType);
        if (file == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择要上传的文件");
        }
        String fileName = cleanFileName(file.getOriginalFilename());
        String ext = extOf(fileName);
        if (!spec.allowsExt(ext)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, typeMessage(spec));
        }
        long size = file.getSize();
        if (size <= 0) {
            throw new BizException(ErrorCode.FILE_EMPTY);
        }
        if (size > spec.maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, sizeMessage(spec));
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件读取失败");
        }
        if (!FileBizTypes.magicMatches(ext, data)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "文件内容与扩展名不匹配");
        }
        String objectKey = buildKey(spec.bizType, ext);
        storage.put(objectKey, data);
        return register(objectKey, fileName, ext, spec, userId, data.length);
    }

    // ---------------- presign ----------------

    public Map<String, Object> presignUpload(PresignUploadRequest req) {
        Long userId = UserContext.requireUserId();
        if (req == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数不能为空");
        }
        FileBizTypes.Spec spec = requireSpec(req.getBizType());
        String fileName = cleanFileName(req.getFileName());
        String ext = extOf(fileName);
        if (!spec.allowsExt(ext)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, typeMessage(spec));
        }
        Long size = req.getSize();
        if (size == null || size <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件大小不合法");
        }
        if (size > spec.maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, sizeMessage(spec));
        }
        if (!FileBizTypes.mimeMatches(ext, req.getContentType())) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "Content-Type 与文件类型不匹配");
        }
        String objectKey = buildKey(spec.bizType, ext);
        long expireAt = System.currentTimeMillis() / 1000 + presignExpireSeconds;
        Map<String, Object> ticket = new LinkedHashMap<>();
        ticket.put("userId", userId);
        ticket.put("bizType", spec.bizType);
        ticket.put("fileName", fileName);
        ticket.put("fileExt", ext);
        ticket.put("size", size);
        try {
            cacheStore.set(PRESIGN_PREFIX + objectKey, objectMapper.writeValueAsString(ticket), presignExpireSeconds);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "生成上传凭证失败");
        }
        String sign = cryptoService.hmacSha256("presign:" + objectKey + ":" + expireAt);
        String uploadUrl = baseUrl() + "/api/file/v1/presign/put?objectKey=" + encode(objectKey)
                + "&e=" + expireAt + "&s=" + sign;
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", FileBizTypes.mimeOf(ext));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("uploadUrl", uploadUrl);
        out.put("objectKey", objectKey);
        out.put("fileKey", objectKey);
        out.put("bucket", spec.bucket);
        out.put("expireAt", expireAt);
        out.put("expireSeconds", presignExpireSeconds);
        out.put("headers", headers);
        return out;
    }

    public Map<String, Object> presignPut(String objectKey, String e, String s, InputStream body) {
        if (objectKey == null || e == null || s == null) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID);
        }
        long expireAt;
        try {
            expireAt = Long.parseLong(e.trim());
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID);
        }
        if (expireAt <= System.currentTimeMillis() / 1000) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID, "上传凭证已过期");
        }
        String expected = cryptoService.hmacSha256("presign:" + objectKey + ":" + expireAt);
        if (!secureEquals(expected, s.trim())) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID);
        }
        Map<String, Object> ticket = readTicket(objectKey);
        if (ticket == null) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID);
        }
        FileBizTypes.Spec spec = requireSpec(str(ticket.get("bizType")));
        String ext = str(ticket.get("fileExt"));
        if (!spec.allowsExt(ext)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, typeMessage(spec));
        }
        storage.checkKey(objectKey);
        byte[] data = readAllLimited(body, spec.maxBytes);
        if (data.length == 0) {
            throw new BizException(ErrorCode.FILE_EMPTY);
        }
        if (!FileBizTypes.magicMatches(ext, data)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "文件内容与扩展名不匹配");
        }
        storage.put(objectKey, data);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objectKey", objectKey);
        out.put("uploaded", true);
        out.put("size", data.length);
        return out;
    }

    public Map<String, Object> presignConfirm(PresignConfirmRequest req) {
        Long userId = UserContext.requireUserId();
        if (req == null || req.getObjectKey() == null || req.getObjectKey().trim().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少 objectKey");
        }
        String objectKey = req.getObjectKey().trim();
        Map<String, Object> ticket = readTicket(objectKey);
        if (ticket == null) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID, "上传凭证不存在或已过期");
        }
        Long owner = ticketLong(ticket.get("userId"));
        if (owner == null || !owner.equals(userId)) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "无权确认该上传");
        }
        FileBizTypes.Spec spec = requireSpec(str(ticket.get("bizType")));
        String ext = str(ticket.get("fileExt"));
        if (!spec.allowsExt(ext)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED, typeMessage(spec));
        }
        if (!storage.exists(objectKey)) {
            throw new BizException(ErrorCode.FILE_PRESIGN_INVALID, "文件尚未上传完成");
        }
        long actual = storage.size(objectKey);
        if (actual <= 0) {
            throw new BizException(ErrorCode.FILE_EMPTY);
        }
        if (actual > spec.maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, sizeMessage(spec));
        }
        Long declared = ticketLong(ticket.get("size"));
        if (req.getSize() != null && req.getSize() != actual) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件大小与上传内容不一致");
        }
        if (declared != null && declared != actual) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件大小与申请上传时不一致");
        }
        Map<String, Object> out = register(objectKey, str(ticket.get("fileName")), ext, spec, userId, actual);
        cacheStore.delete(PRESIGN_PREFIX + objectKey);
        return out;
    }

    // ---------------- access ----------------

    public Map<String, Object> fileUrl(Long fileId) {
        Long userId = UserContext.requireUserId();
        Map<String, Object> row = requireRow(fileId);
        String bucket = str(row.get("bucket"));
        String objectKey = str(row.get("file_key"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fileId", asLong(row.get("id")));
        out.put("objectKey", objectKey);
        out.put("fileName", str(row.get("file_name")));
        out.put("fileType", str(row.get("file_ext")));
        out.put("size", asLong(row.get("size_bytes")));
        out.put("bizType", str(row.get("biz_type")));
        out.put("bucket", bucket);
        if ("public".equals(bucket)) {
            out.put("url", str(row.get("url")));
            out.put("expireSeconds", 0);
            out.put("isPublic", true);
            return out;
        }
        Long owner = asLong(row.get("owner_id"));
        if (!userId.equals(owner) && !UserContext.isAdmin()) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "无权访问该文件");
        }
        long expireAt = System.currentTimeMillis() / 1000 + urlExpireSeconds;
        String sign = cryptoService.hmacSha256("file:" + fileId + ":" + expireAt);
        out.put("url", baseUrl() + "/api/file/v1/signed/" + fileId + "?e=" + expireAt + "&s=" + sign);
        out.put("expireSeconds", urlExpireSeconds);
        out.put("isPublic", false);
        return out;
    }

    public ResponseEntity<Resource> signedResource(Long fileId, String e, String s) {
        if (e == null || s == null) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "缺少访问签名");
        }
        long expireAt;
        try {
            expireAt = Long.parseLong(e.trim());
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问签名无效");
        }
        if (expireAt <= System.currentTimeMillis() / 1000) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问链接已过期");
        }
        String expected = cryptoService.hmacSha256("file:" + fileId + ":" + expireAt);
        if (!secureEquals(expected, s.trim())) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问签名无效");
        }
        Map<String, Object> row = requireRow(fileId);
        return resourceOf(str(row.get("file_key")), str(row.get("file_name")), str(row.get("file_ext")), false);
    }

    public ResponseEntity<Resource> ossResource(String objectKey, String e, String s) {
        if (objectKey == null || e == null || s == null) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "缺少访问签名");
        }
        long expireAt;
        try {
            expireAt = Long.parseLong(e.trim());
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问签名无效");
        }
        if (expireAt <= System.currentTimeMillis() / 1000) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问链接已过期");
        }
        String expected = cryptoService.hmacSha256(objectKey + ":" + expireAt);
        if (!secureEquals(expected, s.trim())) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "访问签名无效");
        }
        if (!storage.exists(objectKey)) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        String name = objectKey.substring(objectKey.lastIndexOf('/') + 1);
        String ext = extOf(name);
        return resourceOf(objectKey, name, ext, false);
    }

    public ResponseEntity<Resource> publicResource(String objectKey) {
        if (objectKey == null || objectKey.trim().isEmpty()) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        Map<String, Object> row = fileInfoMapper.selectByKey(objectKey.trim());
        if (row == null || !"public".equals(str(row.get("bucket")))) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        return resourceOf(str(row.get("file_key")), str(row.get("file_name")), str(row.get("file_ext")), true);
    }

    public Map<String, Object> delete(Long fileId) {
        Long userId = UserContext.requireUserId();
        Map<String, Object> row = requireRow(fileId);
        Long owner = asLong(row.get("owner_id"));
        if (!userId.equals(owner) && !UserContext.isAdmin()) {
            throw new BizException(ErrorCode.FILE_FORBIDDEN, "无权删除该文件");
        }
        fileInfoMapper.markDeleted(fileId);
        storage.delete(str(row.get("file_key")));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fileId", fileId);
        out.put("deleted", true);
        return out;
    }

    // ---------------- helpers ----------------

    private ResponseEntity<Resource> resourceOf(String objectKey, String fileName, String ext, boolean cacheable) {
        if (!storage.exists(objectKey)) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        Resource resource = storage.load(objectKey);
        long length = storage.size(objectKey);
        String mime = FileBizTypes.mimeOf(ext);
        String encodedName = encode(fileName == null || fileName.isEmpty() ? "file" : fileName);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mime))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + encodedName);
        if (length >= 0) {
            builder.contentLength(length);
        }
        if (cacheable) {
            builder.cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic());
        } else {
            builder.header(HttpHeaders.CACHE_CONTROL, "no-store");
        }
        return builder.body(resource);
    }

    private Map<String, Object> register(String objectKey, String fileName, String ext,
                                         FileBizTypes.Spec spec, Long userId, long size) {
        String mime = FileBizTypes.mimeOf(ext);
        String url = spec.isPublic() ? baseUrl() + "/api/file/v1/public/" + objectKey : "";
        Long id = fileInfoMapper.insertFile(objectKey, fileName, ext, mime, size, spec.bizType, spec.bucket, userId, url);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fileId", id);
        out.put("fileKey", objectKey);
        out.put("objectKey", objectKey);
        out.put("fileName", fileName);
        out.put("fileType", ext);
        out.put("mimeType", mime);
        out.put("size", size);
        out.put("bizType", spec.bizType);
        out.put("bucket", spec.bucket);
        out.put("isPublic", spec.isPublic());
        if (spec.isPublic()) {
            out.put("url", url);
        }
        return out;
    }

    private Map<String, Object> requireRow(Long fileId) {
        Map<String, Object> row = fileId == null ? null : fileInfoMapper.selectById(fileId);
        if (row == null) {
            throw new BizException(ErrorCode.FILE_NOT_FOUND);
        }
        return row;
    }

    private Map<String, Object> readTicket(String objectKey) {
        String raw = cacheStore.get(PRESIGN_PREFIX + objectKey);
        if (raw == null) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, Map.class);
        } catch (Exception e) {
            return null;
        }
    }

    private FileBizTypes.Spec requireSpec(String bizType) {
        FileBizTypes.Spec spec = FileBizTypes.get(bizType);
        if (spec == null) {
            throw new BizException(ErrorCode.FILE_BIZ_TYPE_INVALID);
        }
        return spec;
    }

    private String buildKey(String bizType, String ext) {
        String month = LocalDate.now(ZoneId.of("Asia/Shanghai")).format(MONTH_FMT);
        return bizType + "/" + month + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
    }

    private String cleanFileName(String original) {
        if (original == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少文件名");
        }
        String name = original.replace('\\', '/');
        int idx = name.lastIndexOf('/');
        if (idx >= 0) {
            name = name.substring(idx + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        name = sb.toString().trim();
        if (name.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少文件名");
        }
        if (name.length() > 255) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件名过长");
        }
        return name;
    }

    private String extOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).trim().toLowerCase();
    }

    private byte[] readAllLimited(InputStream in, long maxBytes) {
        if (in == null) {
            return new byte[0];
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > maxBytes) {
                    throw new BizException(ErrorCode.FILE_TOO_LARGE, "文件大小超出限制");
                }
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件读取失败");
        }
    }

    private String baseUrl() {
        String base = publicBaseUrl == null ? "" : publicBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base;
    }

    private String typeMessage(FileBizTypes.Spec spec) {
        return "不支持的文件类型，" + spec.bizType + " 仅支持 " + String.join("/", spec.exts);
    }

    private String sizeMessage(FileBizTypes.Spec spec) {
        long mb = spec.maxBytes / (1024L * 1024L);
        return "文件大小超出限制（最大 " + mb + "MB）";
    }

    private static boolean secureEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static Long asLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long ticketLong(Object v) {
        return asLong(v);
    }
}
