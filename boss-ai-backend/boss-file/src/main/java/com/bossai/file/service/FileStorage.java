package com.bossai.file.service;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
public class FileStorage implements StorageAdapter {

    private final Path root;

    public FileStorage(@Value("${boss.file.storage-root:F:/boss_ai/data/files}") String storageRoot) {
        this.root = Paths.get(storageRoot).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException e) {
            throw new IllegalStateException("无法初始化文件存储目录: " + this.root, e);
        }
    }

    @Override
    public String provider() {
        return "local";
    }

    @Override
    public void checkKey(String objectKey) {
        resolve(objectKey);
    }

    @Override
    public void put(String objectKey, byte[] data) {
        writeBytes(objectKey, data);
    }

    @Override
    public Resource load(String objectKey) {
        return new FileSystemResource(resolve(objectKey));
    }

    public Path resolve(String objectKey) {
        StorageAdapter.validateKey(objectKey);
        Path p = root.resolve(objectKey).normalize();
        if (!p.startsWith(root) || p.equals(root)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法的文件路径");
        }
        return p;
    }

    public void writeBytes(String objectKey, byte[] data) {
        Path p = resolve(objectKey);
        try {
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling(p.getFileName().toString() + ".tmp");
            Files.write(tmp, data);
            try {
                Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Files.deleteIfExists(tmp);
                throw e;
            }
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败");
        }
    }

    public boolean exists(String objectKey) {
        return Files.isRegularFile(resolve(objectKey));
    }

    public long size(String objectKey) {
        try {
            return Files.size(resolve(objectKey));
        } catch (IOException e) {
            return -1L;
        }
    }

    public byte[] readHead(String objectKey, int max) {
        Path p = resolve(objectKey);
        try (java.io.InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[max];
            int n = 0;
            while (n < max) {
                int r = in.read(buf, n, max - n);
                if (r < 0) {
                    break;
                }
                n += r;
            }
            if (n == max) {
                return buf;
            }
            byte[] out = new byte[n];
            System.arraycopy(buf, 0, out, 0, n);
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    public void delete(String objectKey) {
        try {
            Files.deleteIfExists(resolve(objectKey));
        } catch (Exception ignored) {
        }
    }
}
