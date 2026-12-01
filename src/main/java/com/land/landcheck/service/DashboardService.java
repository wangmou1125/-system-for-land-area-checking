package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.entity.FeedbackTicket;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.VerifyRecord;
import com.land.landcheck.entity.VerifyTask;
import com.land.landcheck.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * 工作台统计服务。
 *
 * <p>按当前用户角色汇总地块数量、面积、异常/重叠/待实测分布、村组对比、
 * 地类构成、近 6 个月核查趋势与待办数量；农户只统计本人名下地块。</p>
 *
 * <p>注意：当前实现一次性加载地块后在内存聚合，数据量大时应改为 SQL 聚合。</p>
 */
@Service
@RequiredArgsConstructor
public class DashboardService {
    private final PlotMapper plotMapper;
    private final FarmerMapper farmerMapper;
    private final InspectorMapper inspectorMapper;
    private final VerifyTaskMapper taskMapper;
    private final VerifyRecordMapper recordMapper;
    private final FeedbackTicketMapper ticketMapper;

    /**
     * 返回工作台所需的全部统计指标。
     */
    public Map<String, Object> dashboard() {
        LoginUser user = AuthContext.require();
        LambdaQueryWrapper<Plot> pq = new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0);
        if ("FARMER".equals(user.getRole())) pq.eq(Plot::getFarmerId, user.getFarmerId());
        List<Plot> plots = plotMapper.selectList(pq);

        long normal = plots.stream().filter(p -> "NORMAL".equals(p.getAreaStatus())).count();
        long abnormal = plots.stream().filter(p -> "ABNORMAL".equals(p.getAreaStatus())).count();
        long unmeasured = plots.stream().filter(p -> "UNMEASURED".equals(p.getAreaStatus())).count();
        long overlap = plots.stream().filter(p -> p.getOverlapFlag() != null && p.getOverlapFlag() == 1).count();
        BigDecimal totalConfirm = plots.stream().map(Plot::getConfirmArea).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalMeasured = plots.stream().map(Plot::getMeasuredArea).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgDiff = plots.stream().map(Plot::getDiffRate).filter(Objects::nonNull).map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long measuredCount = plots.stream().filter(p -> p.getDiffRate() != null).count();
        BigDecimal avgRate = measuredCount == 0 ? BigDecimal.ZERO : avgDiff.divide(BigDecimal.valueOf(measuredCount), 2, RoundingMode.HALF_UP);

        long pendingTasks;
        long doneTasks;
        long pendingFeedback;
        LambdaQueryWrapper<VerifyTask> tq = new LambdaQueryWrapper<>();
        LambdaQueryWrapper<FeedbackTicket> fq = new LambdaQueryWrapper<>();
        if ("FARMER".equals(user.getRole())) {
            fq.eq(FeedbackTicket::getFarmerId, user.getFarmerId());
            pendingTasks = 0;
            doneTasks = recordMapper.selectCount(new LambdaQueryWrapper<VerifyRecord>()
                    .inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + user.getFarmerId() + " and is_deleted=0"));
        } else {
            pendingTasks = taskMapper.selectCount(tq.ne(VerifyTask::getStatus, "DONE"));
            doneTasks = taskMapper.selectCount(new LambdaQueryWrapper<VerifyTask>().eq(VerifyTask::getStatus, "DONE"));
        }
        pendingFeedback = ticketMapper.selectCount(fq.in(FeedbackTicket::getStatus, List.of("PENDING", "PROCESSING")));

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("plotCount", plots.size());
        overview.put("normalCount", normal);
        overview.put("abnormalCount", abnormal);
        overview.put("unmeasuredCount", unmeasured);
        overview.put("overlapCount", overlap);
        overview.put("totalConfirmArea", totalConfirm.setScale(2, RoundingMode.HALF_UP));
        overview.put("totalMeasuredArea", totalMeasured.setScale(2, RoundingMode.HALF_UP));
        overview.put("avgDiffRate", avgRate);
        overview.put("farmerCount", "FARMER".equals(user.getRole()) ? 1 : farmerMapper.selectCount(null));
        overview.put("inspectorCount", inspectorMapper.selectCount(null));
        overview.put("pendingTaskCount", pendingTasks);
        overview.put("doneTaskCount", doneTasks);
        overview.put("pendingFeedbackCount", pendingFeedback);

        Map<String, long[]> byVillage = new TreeMap<>();
        Map<String, BigDecimal[]> areaByVillage = new TreeMap<>();
        Map<String, Long> byLandType = new TreeMap<>();
        for (Plot p : plots) {
            String v = p.getVillageGroup() == null ? "未分组" : p.getVillageGroup();
            byVillage.computeIfAbsent(v, k -> new long[3]);
            long[] arr = byVillage.get(v);
            arr[0]++;
            if ("ABNORMAL".equals(p.getAreaStatus())) arr[1]++;
            if (p.getOverlapFlag() != null && p.getOverlapFlag() == 1) arr[2]++;
            areaByVillage.computeIfAbsent(v, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            if (p.getConfirmArea() != null) areaByVillage.get(v)[0] = areaByVillage.get(v)[0].add(p.getConfirmArea());
            if (p.getMeasuredArea() != null) areaByVillage.get(v)[1] = areaByVillage.get(v)[1].add(p.getMeasuredArea());
            String lt = p.getLandType() == null ? "未分类" : p.getLandType();
            byLandType.merge(lt, 1L, Long::sum);
        }
        List<Map<String, Object>> villageStats = new ArrayList<>();
        byVillage.forEach((v, arr) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", v);
            m.put("count", arr[0]);
            m.put("abnormal", arr[1]);
            m.put("overlap", arr[2]);
            m.put("confirmArea", areaByVillage.get(v)[0].setScale(1, RoundingMode.HALF_UP));
            m.put("measuredArea", areaByVillage.get(v)[1].setScale(1, RoundingMode.HALF_UP));
            villageStats.add(m);
        });

        List<Map<String, Object>> statusStats = List.of(
                Map.of("name", "面积一致", "value", normal),
                Map.of("name", "面积异常", "value", abnormal),
                Map.of("name", "待实测", "value", unmeasured),
                Map.of("name", "重叠冲突", "value", overlap)
        );
        List<Map<String, Object>> landTypeStats = new ArrayList<>();
        byLandType.forEach((k, v) -> landTypeStats.add(Map.of("name", k, "value", v)));

        List<Map<String, Object>> monthStats = new ArrayList<>();
        // 近 6 个月核查数量：逐月 count，后续可合并为一条 GROUP BY 查询
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = YearMonth.now().minusMonths(i);
            LocalDate start = ym.atDay(1);
            LocalDate end = ym.atEndOfMonth();
            LambdaQueryWrapper<VerifyRecord> rq = new LambdaQueryWrapper<VerifyRecord>()
                    .between(VerifyRecord::getVerifyDate, start, end);
            if ("FARMER".equals(user.getRole()))
                rq.inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + user.getFarmerId() + " and is_deleted=0");
            long count = recordMapper.selectCount(rq);
            LambdaQueryWrapper<VerifyRecord> abq = new LambdaQueryWrapper<VerifyRecord>()
                    .between(VerifyRecord::getVerifyDate, start, end).eq(VerifyRecord::getIsAbnormal, 1);
            if ("FARMER".equals(user.getRole()))
                abq.inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + user.getFarmerId() + " and is_deleted=0");
            long ab = recordMapper.selectCount(abq);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("month", ym.getMonthValue() + "月");
            m.put("count", count);
            m.put("abnormal", ab);
            monthStats.add(m);
        }

        Map<String, Long> feedbackByStatus = new LinkedHashMap<>();
        for (String s : List.of("PENDING", "PROCESSING", "DONE", "REJECTED")) {
            LambdaQueryWrapper<FeedbackTicket> fw = new LambdaQueryWrapper<FeedbackTicket>().eq(FeedbackTicket::getStatus, s);
            if ("FARMER".equals(user.getRole())) fw.eq(FeedbackTicket::getFarmerId, user.getFarmerId());
            feedbackByStatus.put(s, ticketMapper.selectCount(fw));
        }

        List<Map<String, Object>> recentRecords = new ArrayList<>();
        LambdaQueryWrapper<VerifyRecord> rrq = new LambdaQueryWrapper<VerifyRecord>().orderByDesc(VerifyRecord::getId).last("limit 6");
        if ("FARMER".equals(user.getRole()))
            rrq.inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + user.getFarmerId() + " and is_deleted=0");
        for (VerifyRecord r : recordMapper.selectList(rrq)) {
            Plot p = plotMapper.selectById(r.getPlotId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("measuredArea", r.getMeasuredArea());
            m.put("diffRate", r.getDiffRate());
            m.put("isAbnormal", r.getIsAbnormal());
            m.put("verifyDate", r.getVerifyDate());
            recentRecords.add(m);
        }

        List<Map<String, Object>> recentTickets = new ArrayList<>();
        LambdaQueryWrapper<FeedbackTicket> recentFq = new LambdaQueryWrapper<FeedbackTicket>().orderByDesc(FeedbackTicket::getId).last("limit 5");
        if ("FARMER".equals(user.getRole())) recentFq.eq(FeedbackTicket::getFarmerId, user.getFarmerId());
        for (FeedbackTicket t : ticketMapper.selectList(recentFq)) {
            Plot p = plotMapper.selectById(t.getPlotId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("ticketCode", t.getTicketCode());
            m.put("title", t.getTitle());
            m.put("status", t.getStatus());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("createTime", t.getCreateTime());
            recentTickets.add(m);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("overview", overview);
        result.put("villageStats", villageStats);
        result.put("statusStats", statusStats);
        result.put("landTypeStats", landTypeStats);
        result.put("monthStats", monthStats);
        result.put("feedbackStats", feedbackByStatus);
        result.put("recentRecords", recentRecords);
        result.put("recentTickets", recentTickets);
        return result;
    }
}
