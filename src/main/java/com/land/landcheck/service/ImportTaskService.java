package com.land.landcheck.service;

import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.dto.ImportTaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;

/**
 * GeoJSON 异步导入任务服务。
 *
 * <p>上传接口只负责把文件读入内存并提交任务，立即返回 taskId；
 * 实际解析、核算与重叠检测在独立线程池中执行，前端轮询任务状态。</p>
 *
 * <p>任务状态保存在内存中，应用重启后丢失；如需持久化可后续落库。</p>
 */
@Service
@RequiredArgsConstructor
public class ImportTaskService {

    private static final int MAX_TASKS = 100;

    private final PlotService plotService;
    private final ThreadPoolTaskExecutor importExecutor;
    private final Map<String, ImportTaskState> tasks = new ConcurrentHashMap<>();

    /**
     * 提交异步导入任务。
     *
     * @param file 上传的 GeoJSON 文件
     * @param user 当前登录用户，用于异步线程恢复登录上下文
     * @return 初始任务状态
     */
    public ImportTaskState submit(MultipartFile file, LoginUser user) {
        if (file == null || file.isEmpty()) throw new BizException("请选择 GeoJSON 文件");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BizException("读取上传文件失败");
        }
        String name = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()
                ? "land.geojson" : file.getOriginalFilename();

        String taskId = UUID.randomUUID().toString().replace("-", "");
        ImportTaskState state = new ImportTaskState(taskId, name, user.getId(), LocalDateTime.now());
        state.setStatus("PENDING");
        state.setMessage("任务已提交，等待执行");
        tasks.put(taskId, state);
        cleanup();

        try {
            importExecutor.execute(() -> run(state, bytes, name, user));
        } catch (RejectedExecutionException e) {
            tasks.remove(taskId);
            throw new BizException("当前导入任务较多，请稍后重试");
        }
        return state;
    }

    /**
     * 查询任务状态；普通核查员只能查看自己提交的任务，管理员可查看全部。
     */
    public ImportTaskState get(String taskId, LoginUser user) {
        ImportTaskState state = tasks.get(taskId);
        if (state == null) throw new BizException(404, "导入任务不存在或已过期");
        if (!"ADMIN".equals(user.getRole()) && !Objects.equals(state.getOwnerId(), user.getId())) {
            throw new BizException(403, "无权查看该导入任务");
        }
        return state;
    }

    /**
     * 异步线程执行导入：恢复登录上下文，完成后写回状态并清理线程变量。
     */
    private void run(ImportTaskState state, byte[] bytes, String name, LoginUser user) {
        state.setStatus("RUNNING");
        state.setMessage("正在解析并核算面积…");
        AuthContext.set(user);
        try {
            Map<String, Object> result = plotService.importGeoJson(bytes, name);
            state.setResult(result);
            state.setMessage("导入完成：新增 " + result.get("inserted") + " 个，更新 " + result.get("updated") + " 个");
            state.setStatus("SUCCESS");
        } catch (Exception e) {
            state.setError(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            state.setMessage("导入失败");
            state.setStatus("FAILED");
        } finally {
            state.setFinishTime(LocalDateTime.now());
            AuthContext.clear();
        }
    }

    /**
     * 控制内存中任务数量：超过上限时优先清理最早完成的旧任务。
     */
    private void cleanup() {
        if (tasks.size() <= MAX_TASKS) return;
        int remove = tasks.size() - MAX_TASKS;
        tasks.entrySet().stream()
                .filter(e -> "SUCCESS".equals(e.getValue().getStatus()) || "FAILED".equals(e.getValue().getStatus()))
                .sorted(Comparator.comparing(e -> e.getValue().getCreateTime()))
                .limit(remove)
                .map(Map.Entry::getKey)
                .forEach(tasks::remove);
    }
}
