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
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传服务。
 *
 * <p>按“业务类型/年月”分目录保存文件，文件名使用 UUID 防止冲突，
 * 元数据写入 file_info 表。上传时同时校验扩展名白名单、大小与文件头，
 * 防止把可执行文件改名为图片/PDF 绕过检查。</p>
 */
@Service
@RequiredArgsConstructor
public class FileService {
    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp", "pdf", "doc", "docx", "xls", "xlsx", "txt", "zip", "geojson", "json", "csv");

    private final FileInfoMapper fileInfoMapper;

    @Value("${app.upload-path:./uploads}")
    private String uploadPath;

    /**
     * 保存上传文件并写入文件表，返回文件元数据。
     */
    public FileInfo upload(MultipartFile file, String bizType, Long bizId) {
        if (file == null || file.isEmpty()) throw new BizException("请选择要上传的文件");
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
        // 扩展名白名单：只允许常见图片、文档、表格与地理数据
        if (!ALLOWED.contains(ext)) throw new BizException("不支持的文件类型：" + ext);
        if (file.getSize() > 50L * 1024 * 1024) throw new BizException("文件大小不能超过 50MB");
        validateContent(file, ext);

        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String dir = (bizType == null ? "common" : bizType.toLowerCase(Locale.ROOT)) + "/" + month;
        String stored = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path root = Paths.get(uploadPath).toAbsolutePath().normalize();
        // 规范化后校验路径，防止 ../ 目录穿越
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


    /**
     * 根据扩展名校验文件头，拦截“改名绕过”的非法文件。
     */
    private void validateContent(MultipartFile file, String ext) {
        byte[] head = new byte[12];
        int len;
        try (InputStream in = file.getInputStream()) {
            len = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            throw new BizException("读取上传文件失败");
        }
        if (len < 2) throw new BizException("文件内容为空或格式不正确");

        boolean ok;
        switch (ext) {
            case "jpg", "jpeg" -> ok = startsWith(head, len, 0xFF, 0xD8, 0xFF);
            case "png" -> ok = startsWith(head, len, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "gif" -> ok = startsWith(head, len, 'G', 'I', 'F', '8');
            case "bmp" -> ok = startsWith(head, len, 'B', 'M');
            case "webp" -> ok = startsWith(head, len, 'R', 'I', 'F', 'F') && len >= 12
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            case "pdf" -> ok = startsWith(head, len, '%', 'P', 'D', 'F');
            case "docx", "xlsx", "zip" -> ok = startsWith(head, len, 'P', 'K');
            case "doc", "xls" -> ok = startsWith(head, len, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1);
            case "txt", "csv", "json", "geojson" -> ok = isTextContent(file);
            default -> ok = true;
        }
        if (!ok) throw new BizException("文件内容与扩展名不匹配：" + ext);
    }

    private boolean startsWith(byte[] data, int len, int... signature) {
        if (len < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((data[i] & 0xFF) != signature[i]) return false;
        }
        return true;
    }

    /**
     * 文本类文件做简单二进制检测：前 512 字节出现 NUL 视为非文本。
     */
    private boolean isTextContent(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] sample = in.readNBytes(512);
            for (byte b : sample) {
                if (b == 0) return false;
            }
            return true;
        } catch (IOException e) {
            return false;
        }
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
