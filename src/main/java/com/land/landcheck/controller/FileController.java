package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.entity.FileInfo;
import com.land.landcheck.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 通用文件上传接口，返回文件元数据供业务表引用。
 */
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
