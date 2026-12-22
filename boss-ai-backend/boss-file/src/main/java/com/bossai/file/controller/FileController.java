package com.bossai.file.controller;

import com.bossai.common.result.Result;
import com.bossai.file.dto.PresignConfirmRequest;
import com.bossai.file.dto.PresignUploadRequest;
import com.bossai.file.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriUtils;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/file/v1")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping("/upload")
    public Result<Map<String, Object>> upload(@RequestParam(value = "file", required = false) MultipartFile file,
                                              @RequestParam(value = "bizType", required = false) String bizType) {
        return Result.ok(fileService.upload(file, bizType));
    }

    @PostMapping("/presign/upload")
    public Result<Map<String, Object>> presignUpload(@RequestBody(required = false) PresignUploadRequest req) {
        return Result.ok(fileService.presignUpload(req));
    }

    @PostMapping("/presign/confirm")
    public Result<Map<String, Object>> presignConfirm(@RequestBody(required = false) PresignConfirmRequest req) {
        return Result.ok(fileService.presignConfirm(req));
    }

    @RequestMapping(value = "/presign/put", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<Map<String, Object>> presignPut(@RequestParam(value = "objectKey", required = false) String objectKey,
                                                  @RequestParam(value = "e", required = false) String e,
                                                  @RequestParam(value = "s", required = false) String s,
                                                  HttpServletRequest request) throws IOException {
        return Result.ok(fileService.presignPut(objectKey, e, s, request.getInputStream()));
    }

    @GetMapping("/files/{fileId}/url")
    public Result<Map<String, Object>> fileUrl(@PathVariable("fileId") Long fileId) {
        return Result.ok(fileService.fileUrl(fileId));
    }

    @DeleteMapping("/files/{fileId}")
    public Result<Map<String, Object>> delete(@PathVariable("fileId") Long fileId) {
        return Result.ok(fileService.delete(fileId));
    }

    @GetMapping("/signed/{fileId}")
    public ResponseEntity<Resource> signed(@PathVariable("fileId") Long fileId,
                                           @RequestParam(value = "e", required = false) String e,
                                           @RequestParam(value = "s", required = false) String s) {
        return fileService.signedResource(fileId, e, s);
    }

    @GetMapping("/public/**")
    public ResponseEntity<Resource> publicResource(HttpServletRequest request) {
        return fileService.publicResource(extractKey(request, "/api/file/v1/public/"));
    }

    @GetMapping("/oss/**")
    public ResponseEntity<Resource> ossResource(HttpServletRequest request,
                                                @RequestParam(value = "e", required = false) String e,
                                                @RequestParam(value = "s", required = false) String s) {
        return fileService.ossResource(extractKey(request, "/api/file/v1/oss/"), e, s);
    }

    private String extractKey(HttpServletRequest request, String prefix) {
        String uri = request.getRequestURI();
        int idx = uri.indexOf(prefix);
        if (idx < 0) {
            return null;
        }
        String raw = uri.substring(idx + prefix.length());
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return UriUtils.decode(raw, StandardCharsets.UTF_8);
    }
}
