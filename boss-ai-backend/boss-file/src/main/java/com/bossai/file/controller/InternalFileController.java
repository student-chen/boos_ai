package com.bossai.file.controller;

import com.bossai.common.result.Result;
import com.bossai.file.service.StorageAdapterRouter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalFileController {

    private final StorageAdapterRouter storageAdapterRouter;

    @GetMapping("/channels/status")
    public Result<Map<String, Object>> channelsStatus() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("storage", storageAdapterRouter.status());
        return Result.ok(m);
    }
}
