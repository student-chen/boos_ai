package com.bossai.admin.support;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** 导出响应构造：xlsx 文件流 + 安全的 Content-Disposition（防 CRLF/路径穿越） */
public final class ExportSupport {

    public static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private ExportSupport() {
    }

    public static ResponseEntity<byte[]> xlsx(String asciiFilename, String displayFilename, byte[] data) {
        String ascii = safeFilename(asciiFilename, "export.xlsx");
        String display = safeFilename(displayFilename, ascii);
        String encoded;
        try {
            encoded = URLEncoder.encode(display, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            encoded = ascii;
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX);
        headers.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded);
        headers.setContentLength(data.length);
        headers.setCacheControl(CacheControl.noStore());
        headers.set("X-Content-Type-Options", "nosniff");
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    public static String safeFilename(String name, String fallback) {
        if (name == null) {
            return fallback;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length() && sb.length() < 100; i++) {
            char c = name.charAt(i);
            if (c < 0x20 || c == 0x7f) {
                continue;
            }
            if (c == '"' || c == '\\' || c == '/' || c == ':' || c == '*' || c == '?' || c == '<' || c == '>' || c == '|') {
                continue;
            }
            if (c == '\t') {
                continue;
            }
            sb.append(c);
        }
        String s = sb.toString().trim();
        if (s.isEmpty() || s.equals(".") || s.equals("..")) {
            return fallback;
        }
        return s;
    }
}
