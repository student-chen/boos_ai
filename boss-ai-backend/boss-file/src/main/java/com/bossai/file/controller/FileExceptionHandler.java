package com.bossai.file.controller;

import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class FileExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleMaxSize(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.FILE_TOO_LARGE));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Result<Void>> handleMultipart(MultipartException e) {
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof MaxUploadSizeExceededException) {
                return ResponseEntity.badRequest().body(Result.fail(ErrorCode.FILE_TOO_LARGE));
            }
            cause = cause.getCause();
        }
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.BAD_REQUEST.getCode(), "文件上传请求格式错误"));
    }
}
