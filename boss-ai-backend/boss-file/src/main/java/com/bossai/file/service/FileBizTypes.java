package com.bossai.file.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class FileBizTypes {

    public static final class Spec {
        public final String bizType;
        public final String bucket;
        public final long maxBytes;
        public final Set<String> exts;

        Spec(String bizType, String bucket, long maxBytes, String... exts) {
            this.bizType = bizType;
            this.bucket = bucket;
            this.maxBytes = maxBytes;
            this.exts = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(exts)));
        }

        public boolean isPublic() {
            return "public".equals(bucket);
        }

        public boolean allowsExt(String ext) {
            return ext != null && exts.contains(ext);
        }
    }

    private static final long MB = 1024L * 1024L;
    private static final Map<String, Spec> SPECS = new LinkedHashMap<>();

    static {
        register(new Spec("avatar", "public", 2 * MB, "jpg", "jpeg", "png", "webp"));
        register(new Spec("company_logo", "public", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("company_photo", "public", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("banner", "public", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("article_cover", "public", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("chat_image", "private", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("feedback", "private", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("license", "private", 10 * MB, "jpg", "jpeg", "png", "webp", "gif"));
        register(new Spec("resume_attachment", "private", 20 * MB, "pdf", "doc", "docx"));
    }

    private FileBizTypes() {
    }

    private static void register(Spec spec) {
        SPECS.put(spec.bizType, spec);
    }

    public static Spec get(String bizType) {
        if (bizType == null) {
            return null;
        }
        return SPECS.get(bizType.trim().toLowerCase());
    }

    public static String mimeOf(String ext) {
        if (ext == null) {
            return "application/octet-stream";
        }
        switch (ext.toLowerCase()) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "webp":
                return "image/webp";
            case "gif":
                return "image/gif";
            case "pdf":
                return "application/pdf";
            case "doc":
                return "application/msword";
            case "docx":
                return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default:
                return "application/octet-stream";
        }
    }

    public static boolean mimeMatches(String ext, String contentType) {
        if (contentType == null || contentType.trim().isEmpty()) {
            return true;
        }
        String ct = contentType.trim().toLowerCase();
        int semi = ct.indexOf(';');
        if (semi > 0) {
            ct = ct.substring(0, semi).trim();
        }
        if ("application/octet-stream".equals(ct)) {
            return true;
        }
        String expected = mimeOf(ext);
        if (expected.equals(ct)) {
            return true;
        }
        if (("jpg".equals(ext) || "jpeg".equals(ext)) && ("image/jpg".equals(ct) || "image/pjpeg".equals(ct))) {
            return true;
        }
        return "png".equals(ext) && "image/x-png".equals(ct);
    }

    public static boolean magicMatches(String ext, byte[] data) {
        if (data == null || ext == null) {
            return false;
        }
        switch (ext.toLowerCase()) {
            case "jpg":
            case "jpeg":
                return data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF;
            case "png":
                if (data.length < 8) {
                    return false;
                }
                int[] png = {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
                for (int i = 0; i < png.length; i++) {
                    if ((data[i] & 0xFF) != png[i]) {
                        return false;
                    }
                }
                return true;
            case "gif":
                return data.length >= 6 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8'
                        && (data[4] == '7' || data[4] == '9') && data[5] == 'a';
            case "webp":
                return data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                        && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
            case "pdf":
                return data.length >= 5 && data[0] == '%' && data[1] == 'P' && data[2] == 'D' && data[3] == 'F' && data[4] == '-';
            case "doc":
                if (data.length < 8) {
                    return false;
                }
                int[] ole = {0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1};
                for (int i = 0; i < ole.length; i++) {
                    if ((data[i] & 0xFF) != ole[i]) {
                        return false;
                    }
                }
                return true;
            case "docx":
                return data.length >= 4 && data[0] == 'P' && data[1] == 'K' && data[2] == 0x03 && data[3] == 0x04;
            default:
                return false;
        }
    }
}
