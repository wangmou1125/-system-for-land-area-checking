package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.dto.VerifyReq;
import com.land.landcheck.entity.*;
import com.land.landcheck.mapper.*;
import com.land.landcheck.util.CodeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 核查业务服务。
 *
 * <p>负责核查任务的分页与状态流转（PENDING → PROCESSING → DONE），以及核查记录：
 * 录入实测面积后重算差值与差异率、判定是否异常、回写地块状态并自动办结任务。
 * 所有状态变化都会写入任务日志与系统操作日志，便于追溯。</p>
 */
@Service
@RequiredArgsConstructor
public class VerifyService {
    private final VerifyTaskMapper taskMapper;
    private final VerifyTaskLogMapper taskLogMapper;
    private final VerifyRecordMapper recordMapper;
    private final PlotMapper plotMapper;
    private final InspectorMapper inspectorMapper;
    private final SysUserMapper userMapper;
    private final ConfigService configService;
    private final LogService logService;

    /**
     * 分页查询核查任务，支持按状态、关键字与地块过滤，并补充地块与核查员信息。
     */
    public Page<Map<String, Object>> taskPage(int pageNum, int pageSize, String status, String keyword, Long plotId) {
        LambdaQueryWrapper<VerifyTask> q = new LambdaQueryWrapper<>();
        LoginUser user = AuthContext.require();
        if ("INSPECTOR".equals(user.getRole()) && user.getInspectorId() != null) {
            // 核查人员可查看全部任务，但默认自己的排在前面
        }
        if (status != null && !status.isBlank()) q.eq(VerifyTask::getStatus, status);
        if (plotId != null) q.eq(VerifyTask::getPlotId, plotId);
        if (keyword != null && !keyword.isBlank()) {
            List<Long> plotIds = plotMapper.selectList(new LambdaQueryWrapper<Plot>()
                            .like(Plot::getPlotCode, keyword).or().like(Plot::getOwnerName, keyword))
                    .stream().map(Plot::getId).toList();
            q.and(w -> {
                w.like(VerifyTask::getTaskName, keyword).or().like(VerifyTask::getTaskCode, keyword);
                if (!plotIds.isEmpty()) w.or().in(VerifyTask::getPlotId, plotIds);
            });
        }
        q.orderByDesc(VerifyTask::getId);
        return enrichTasks(taskMapper.selectPage(new Page<>(pageNum, pageSize), q));
    }

    private Page<Map<String, Object>> enrichTasks(Page<VerifyTask> page) {
        Map<Long, Plot> plots = new HashMap<>();
        Map<Long, String> inspectors = new HashMap<>();
        if (!page.getRecords().isEmpty()) {
            Set<Long> pids = new HashSet<>();
            Set<Long> iids = new HashSet<>();
            page.getRecords().forEach(t -> {
                pids.add(t.getPlotId());
                if (t.getInspectorId() != null) iids.add(t.getInspectorId());
            });
            plotMapper.selectBatchIds(pids).forEach(p -> plots.put(p.getId(), p));
            if (!iids.isEmpty()) inspectorMapper.selectBatchIds(iids).forEach(i -> inspectors.put(i.getId(), i.getInspectorName()));
        }
        Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("task", t);
            Plot p = plots.get(t.getPlotId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("confirmArea", p == null ? null : p.getConfirmArea());
            m.put("inspectorName", inspectors.getOrDefault(t.getInspectorId(), ""));
            return m;
        }).toList());
        return result;
    }

    /**
     * 创建核查任务：自动生成任务编号、默认 PENDING，并写入任务日志。
     */
    @Transactional
    public VerifyTask createTask(VerifyTask task) {
        if (task.getPlotId() == null) throw new BizException("请选择核查地块");
        Plot plot = plotMapper.selectById(task.getPlotId());
        if (plot == null) throw new BizException("地块不存在");
        task.setId(null);
        task.setTaskCode(CodeUtil.next("TK"));
        task.setStatus("PENDING");
        task.setCreateTime(LocalDateTime.now());
        if (task.getTaskName() == null || task.getTaskName().isBlank()) task.setTaskName(plot.getPlotCode() + " 地块面积核查");
        if (task.getInspectorId() != null) {
            Inspector ins = inspectorMapper.selectById(task.getInspectorId());
            if (ins == null) throw new BizException("核查人员不存在");
        }
        taskMapper.insert(task);
        addLog(task.getId(), "创建任务", "下达核查任务：" + task.getTaskName());
        logService.record("核查任务", "创建核查任务 " + task.getTaskCode(), "POST", task.getTaskName());
        return task;
    }

    /**
     * 更新任务状态；置为 DONE 时记录完成时间。
     */
    @Transactional
    public void updateTaskStatus(Long id, String status) {
        VerifyTask task = taskMapper.selectById(id);
        if (task == null) throw new BizException("任务不存在");
        List<String> allowed = List.of("PENDING", "PROCESSING", "DONE");
        if (!allowed.contains(status)) throw new BizException("任务状态不正确");
        task.setStatus(status);
        if ("DONE".equals(status)) task.setFinishTime(LocalDateTime.now());
        taskMapper.updateById(task);
        addLog(id, "更新状态", "任务状态变更为 " + statusLabel(status));
        logService.record("核查任务", "更新任务状态 " + task.getTaskCode() + " -> " + statusLabel(status), "PUT", null);
    }

    /**
     * 查询任务流转日志，并补充操作人姓名。
     */
    public List<Map<String, Object>> taskLogs(Long taskId) {
        List<VerifyTaskLog> logs = taskLogMapper.selectList(new LambdaQueryWrapper<VerifyTaskLog>().eq(VerifyTaskLog::getTaskId, taskId).orderByDesc(VerifyTaskLog::getId));
        List<Map<String, Object>> list = new ArrayList<>();
        for (VerifyTaskLog l : logs) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("log", l);
            SysUser u = l.getOperatorId() == null ? null : userMapper.selectById(l.getOperatorId());
            m.put("operatorName", u == null ? "系统" : u.getRealName());
            list.add(m);
        }
        return list;
    }

    /**
     * 分页查询核查记录，支持关键字、异常标记和地块过滤。
     */
    public Page<Map<String, Object>> recordPage(int pageNum, int pageSize, String keyword, Integer abnormal, Long plotId) {
        LambdaQueryWrapper<VerifyRecord> q = new LambdaQueryWrapper<>();
        if (plotId != null) q.eq(VerifyRecord::getPlotId, plotId);
        if (abnormal != null) q.eq(VerifyRecord::getIsAbnormal, abnormal);
        if (keyword != null && !keyword.isBlank()) {
            List<Long> plotIds = plotMapper.selectList(new LambdaQueryWrapper<Plot>()
                            .like(Plot::getPlotCode, keyword).or().like(Plot::getOwnerName, keyword))
                    .stream().map(Plot::getId).toList();
            if (plotIds.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            q.in(VerifyRecord::getPlotId, plotIds);
        }
        q.orderByDesc(VerifyRecord::getId);
        Page<VerifyRecord> page = recordMapper.selectPage(new Page<>(pageNum, pageSize), q);
        Map<Long, Plot> plots = new HashMap<>();
        Map<Long, String> inspectors = new HashMap<>();
        if (!page.getRecords().isEmpty()) {
            Set<Long> pids = new HashSet<>();
            Set<Long> iids = new HashSet<>();
            page.getRecords().forEach(r -> {
                pids.add(r.getPlotId());
                if (r.getInspectorId() != null) iids.add(r.getInspectorId());
            });
            plotMapper.selectBatchIds(pids).forEach(p -> plots.put(p.getId(), p));
            if (!iids.isEmpty()) inspectorMapper.selectBatchIds(iids).forEach(i -> inspectors.put(i.getId(), i.getInspectorName()));
        }
        Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("record", r);
            Plot p = plots.get(r.getPlotId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("villageGroup", p == null ? "" : p.getVillageGroup());
            m.put("inspectorName", inspectors.getOrDefault(r.getInspectorId(), ""));
            return m;
        }).toList());
        return result;
    }

    /**
     * 提交核查结果。
     *
     * <p>校验实测面积后计算差值、差异率，按系统阈值判定异常；
     * 同步更新地块的面积与状态，若关联任务则自动置为 DONE 并记录日志。</p>
     */
    @Transactional
    public VerifyRecord createRecord(VerifyReq req) {
        if (req.getPlotId() == null) throw new BizException("请选择核查地块");
        Plot plot = plotMapper.selectById(req.getPlotId());
        if (plot == null) throw new BizException("地块不存在");
        BigDecimal measured = req.getMeasuredArea();
        if (measured == null || measured.compareTo(BigDecimal.ZERO) <= 0) throw new BizException("请填写有效的实测面积");
        measured = measured.setScale(4, RoundingMode.HALF_UP);
        BigDecimal confirm = plot.getConfirmArea() == null ? measured : plot.getConfirmArea();
        BigDecimal diff = measured.subtract(confirm).setScale(4, RoundingMode.HALF_UP);
        BigDecimal rate = confirm.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : diff.multiply(BigDecimal.valueOf(100)).divide(confirm, 2, RoundingMode.HALF_UP);
        boolean abnormal = rate.abs().compareTo(BigDecimal.valueOf(configService.threshold())) > 0;

        LoginUser user = AuthContext.require();
        VerifyRecord record = new VerifyRecord();
        record.setTaskId(req.getTaskId());
        record.setPlotId(plot.getId());
        record.setInspectorId(user.getInspectorId());
        record.setMeasuredArea(measured);
        record.setConfirmArea(confirm);
        record.setDiffArea(diff);
        record.setDiffRate(rate);
        record.setIsAbnormal(abnormal ? 1 : 0);
        record.setConclusion(req.getConclusion());
        record.setVerifyDate(req.getVerifyDate() == null ? LocalDate.now() : req.getVerifyDate());
        record.setRemark(req.getRemark());
        recordMapper.insert(record);

        plot.setMeasuredArea(measured);
        plot.setDiffArea(diff);
        plot.setDiffRate(rate);
        plot.setAreaStatus(abnormal ? "ABNORMAL" : "NORMAL");
        plotMapper.updateById(plot);

        if (req.getTaskId() != null) {
            VerifyTask task = taskMapper.selectById(req.getTaskId());
            if (task != null) {
                task.setStatus("DONE");
                task.setFinishTime(LocalDateTime.now());
                taskMapper.updateById(task);
                addLog(task.getId(), "完成核查", "实测 " + measured + " 亩，确权 " + confirm + " 亩，差异率 " + rate + "%");
            }
        }
        logService.record("核查记录", "提交核查结果 " + plot.getPlotCode() + (abnormal ? "（异常）" : ""), "POST", null);
        return record;
    }

    private void addLog(Long taskId, String action, String content) {
        VerifyTaskLog log = new VerifyTaskLog();
        log.setTaskId(taskId);
        log.setOperatorId(AuthContext.userId());
        log.setAction(action);
        log.setContent(content);
        taskLogMapper.insert(log);
    }

    private String statusLabel(String status) {
        return switch (status) {
            case "PENDING" -> "待核查";
            case "PROCESSING" -> "核查中";
            case "DONE" -> "已完成";
            default -> status;
        };
    }
}
