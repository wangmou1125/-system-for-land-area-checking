package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.entity.FileInfo;
import com.land.landcheck.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {
    private final FileService fileService;

    @PostMapping("/upload")
    public Result<FileInfo> upload(@RequestParam("file") MultipartFile file,
                                   @RequestParam(required = false) String bizType,
                                   @RequestParam(required = false) Long bizId) {
        return Result.ok(fileService.upload(file, bizType == null ? "COMMON" : bizType, bizId));
    }
}
