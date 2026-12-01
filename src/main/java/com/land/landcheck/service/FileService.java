package com.land.landcheck.service;

import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.entity.FileInfo;
import com.land.landcheck.mapper.FileInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {
    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp", "pdf", "doc", "docx", "xls", "xlsx", "txt", "zip", "geojson", "json", "csv");

    private final FileInfoMapper fileInfoMapper;

    @Value("${app.upload-path:./uploads}")
    private String uploadPath;

    public FileInfo upload(MultipartFile file, String bizType, Long bizId) {
        if (file == null || file.isEmpty()) throw new BizException("请选择要上传的文件");
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(ext)) throw new BizException("不支持的文件类型：" + ext);
        if (file.getSize() > 50L * 1024 * 1024) throw new BizException("文件大小不能超过 50MB");

        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String dir = (bizType == null ? "common" : bizType.toLowerCase(Locale.ROOT)) + "/" + month;
        String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path root = Paths.get(uploadPath).toAbsolutePath().normalize();
        Path target = root.resolve(dir).resolve(stored).normalize();
        if (!target.startsWith(root)) throw new BizException("非法的文件路径");
        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (IOException e) {
            throw new BizException("文件保存失败：" + e.getMessage());
        }

        FileInfo info = new FileInfo();
        info.setFileName(stored);
        info.setOriginalName(original);
        info.setFilePath("uploads/" + dir + "/" + stored);
        info.setFileSize(file.getSize());
        info.setFileType(ext);
        info.setBizType(bizType);
        info.setBizId(bizId);
        info.setUploaderId(AuthContext.userId());
        fileInfoMapper.insert(info);
        return info;
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || !relativePath.startsWith("uploads/")) return;
        try {
            Path root = Paths.get(uploadPath).toAbsolutePath().normalize();
            Path file = root.resolve(relativePath.substring("uploads/".length())).normalize();
            if (file.startsWith(root)) Files.deleteIfExists(file);
        } catch (Exception ignored) {
        }
    }
}
