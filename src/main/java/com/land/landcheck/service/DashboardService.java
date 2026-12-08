package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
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
import java.util.stream.Collectors;

/**
 * 工作台统计服务。
 *
 * <p>按当前用户角色汇总地块数量、面积、异常/重叠/待实测分布、村组对比、
 * 地类构成、近 6 个月核查趋势与待办数量；农户只统计本人名下地块。</p>
 *
 * <p>统计口径全部下推到 SQL（COUNT/SUM/GROUP BY），避免把整张地块表加载到内存；
 * 列表类数据再批量回查关联表，消除逐条查询。</p>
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
        boolean farmer = "FARMER".equals(user.getRole());
        Long farmerId = farmer ? (user.getFarmerId() == null ? -1L : user.getFarmerId()) : null;

        Map<String, Object> overview = buildOverview(farmer, farmerId);
        List<Map<String, Object>> villageStats = buildVillageStats(farmer, farmerId);
        List<Map<String, Object>> landTypeStats = buildLandTypeStats(farmer, farmerId);
        List<Map<String, Object>> monthStats = buildMonthStats(farmer, farmerId);
        Map<String, Long> feedbackStats = buildFeedbackStats(farmer, farmerId);

        long pendingFeedback = feedbackStats.getOrDefault("PENDING", 0L) + feedbackStats.getOrDefault("PROCESSING", 0L);
        long pendingTasks;
        long doneTasks;
        if (farmer) {
            pendingTasks = 0;
            doneTasks = recordMapper.selectCount(new LambdaQueryWrapper<VerifyRecord>()
                    .inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + farmerId + " and is_deleted=0"));
        } else {
            pendingTasks = taskMapper.selectCount(new LambdaQueryWrapper<VerifyTask>().ne(VerifyTask::getStatus, "DONE"));
            doneTasks = taskMapper.selectCount(new LambdaQueryWrapper<VerifyTask>().eq(VerifyTask::getStatus, "DONE"));
        }

        overview.put("farmerCount", farmer ? 1 : farmerMapper.selectCount(null));
        overview.put("inspectorCount", inspectorMapper.selectCount(null));
        overview.put("pendingTaskCount", pendingTasks);
        overview.put("doneTaskCount", doneTasks);
        overview.put("pendingFeedbackCount", pendingFeedback);

        List<Map<String, Object>> statusStats = List.of(
                Map.of("name", "面积一致", "value", overview.get("normalCount")),
                Map.of("name", "面积异常", "value", overview.get("abnormalCount")),
                Map.of("name", "待实测", "value", overview.get("unmeasuredCount")),
                Map.of("name", "重叠冲突", "value", overview.get("overlapCount"))
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("overview", overview);
        result.put("villageStats", villageStats);
        result.put("statusStats", statusStats);
        result.put("landTypeStats", landTypeStats);
        result.put("monthStats", monthStats);
        result.put("feedbackStats", feedbackStats);
        result.put("recentRecords", buildRecentRecords(farmer, farmerId));
        result.put("recentTickets", buildRecentTickets(farmer, farmerId));
        return result;
    }

    /**
     * 地块总览：一条聚合 SQL 完成数量、面积与平均差异率统计。
     */
    private Map<String, Object> buildOverview(boolean farmer, Long farmerId) {
        QueryWrapper<Plot> q = new QueryWrapper<>();
        q.select(
                        "COUNT(*) AS plotCount",
                        "COALESCE(SUM(CASE WHEN area_status='NORMAL' THEN 1 ELSE 0 END),0) AS normalCount",
                        "COALESCE(SUM(CASE WHEN area_status='ABNORMAL' THEN 1 ELSE 0 END),0) AS abnormalCount",
                        "COALESCE(SUM(CASE WHEN area_status='UNMEASURED' THEN 1 ELSE 0 END),0) AS unmeasuredCount",
                        "COALESCE(SUM(CASE WHEN overlap_flag=1 THEN 1 ELSE 0 END),0) AS overlapCount",
                        "COALESCE(SUM(confirm_area),0) AS totalConfirmArea",
                        "COALESCE(SUM(measured_area),0) AS totalMeasuredArea",
                        "AVG(ABS(diff_rate)) AS avgDiffRate")
                .eq("is_deleted", 0);
        if (farmer) q.eq("farmer_id", farmerId);
        List<Map<String, Object>> rows = plotMapper.selectMaps(q);
        Map<String, Object> row = rows.isEmpty() ? Collections.emptyMap() : rows.get(0);

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("plotCount", asLong(row.get("plotCount")));
        overview.put("normalCount", asLong(row.get("normalCount")));
        overview.put("abnormalCount", asLong(row.get("abnormalCount")));
        overview.put("unmeasuredCount", asLong(row.get("unmeasuredCount")));
        overview.put("overlapCount", asLong(row.get("overlapCount")));
        overview.put("totalConfirmArea", asDecimal(row.get("totalConfirmArea")).setScale(2, RoundingMode.HALF_UP));
        overview.put("totalMeasuredArea", asDecimal(row.get("totalMeasuredArea")).setScale(2, RoundingMode.HALF_UP));
        overview.put("avgDiffRate", asDecimal(row.get("avgDiffRate")).setScale(2, RoundingMode.HALF_UP));
        return overview;
    }

    /**
     * 村组对比：按 village_group 分组统计数量、异常、重叠与面积。
     */
    private List<Map<String, Object>> buildVillageStats(boolean farmer, Long farmerId) {
        QueryWrapper<Plot> q = new QueryWrapper<>();
        q.select(
                        "COALESCE(village_group,'未分组') AS name",
                        "COUNT(*) AS plotCount",
                        "COALESCE(SUM(CASE WHEN area_status='ABNORMAL' THEN 1 ELSE 0 END),0) AS abnormalCount",
                        "COALESCE(SUM(CASE WHEN overlap_flag=1 THEN 1 ELSE 0 END),0) AS overlapCount",
                        "COALESCE(SUM(confirm_area),0) AS confirmArea",
                        "COALESCE(SUM(measured_area),0) AS measuredArea")
                .eq("is_deleted", 0);
        if (farmer) q.eq("farmer_id", farmerId);
        q.groupBy("COALESCE(village_group,'未分组')").orderByAsc("name");

        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : plotMapper.selectMaps(q)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", asText(row.get("name"), "未分组"));
            m.put("count", asLong(row.get("plotCount")));
            m.put("abnormal", asLong(row.get("abnormalCount")));
            m.put("overlap", asLong(row.get("overlapCount")));
            m.put("confirmArea", asDecimal(row.get("confirmArea")).setScale(1, RoundingMode.HALF_UP));
            m.put("measuredArea", asDecimal(row.get("measuredArea")).setScale(1, RoundingMode.HALF_UP));
            list.add(m);
        }
        return list;
    }

    /**
     * 地类构成：按 land_type 分组计数。
     */
    private List<Map<String, Object>> buildLandTypeStats(boolean farmer, Long farmerId) {
        QueryWrapper<Plot> q = new QueryWrapper<>();
        q.select("COALESCE(land_type,'未分类') AS name", "COUNT(*) AS value").eq("is_deleted", 0);
        if (farmer) q.eq("farmer_id", farmerId);
        q.groupBy("COALESCE(land_type,'未分类')").orderByAsc("name");
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : plotMapper.selectMaps(q)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", asText(row.get("name"), "未分类"));
            m.put("value", asLong(row.get("value")));
            list.add(m);
        }
        return list;
    }

    /**
     * 近 6 个月核查趋势：一条 GROUP BY 查询后按月份补齐空档。
     */
    private List<Map<String, Object>> buildMonthStats(boolean farmer, Long farmerId) {
        YearMonth current = YearMonth.now();
        LocalDate start = current.minusMonths(5).atDay(1);
        LocalDate end = current.atEndOfMonth();
        QueryWrapper<VerifyRecord> q = new QueryWrapper<>();
        q.select("DATE_FORMAT(verify_date,'%Y-%m') AS ym",
                        "COUNT(*) AS recordCount",
                        "COALESCE(SUM(CASE WHEN is_abnormal=1 THEN 1 ELSE 0 END),0) AS abnormalCount")
                .ge("verify_date", start)
                .le("verify_date", end)
                .groupBy("ym");
        if (farmer) {
            q.inSql("plot_id", "select id from plot where farmer_id=" + farmerId + " and is_deleted=0");
        }
        Map<String, long[]> byMonth = new HashMap<>();
        for (Map<String, Object> row : recordMapper.selectMaps(q)) {
            byMonth.put(asText(row.get("ym"), ""), new long[]{asLong(row.get("recordCount")), asLong(row.get("abnormalCount"))});
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = current.minusMonths(i);
            long[] arr = byMonth.getOrDefault(ym.toString(), new long[]{0, 0});
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("month", ym.getMonthValue() + "月");
            m.put("count", arr[0]);
            m.put("abnormal", arr[1]);
            list.add(m);
        }
        return list;
    }

    /**
     * 工单状态分布：一条 GROUP BY 查询，缺失状态补 0。
     */
    private Map<String, Long> buildFeedbackStats(boolean farmer, Long farmerId) {
        Map<String, Long> stats = new LinkedHashMap<>();
        for (String s : List.of("PENDING", "PROCESSING", "DONE", "REJECTED")) stats.put(s, 0L);
        QueryWrapper<FeedbackTicket> q = new QueryWrapper<>();
        q.select("status", "COUNT(*) AS value");
        if (farmer) q.eq("farmer_id", farmerId);
        q.groupBy("status");
        for (Map<String, Object> row : ticketMapper.selectMaps(q)) {
            String status = asText(row.get("status"), "");
            if (stats.containsKey(status)) stats.put(status, asLong(row.get("value")));
        }
        return stats;
    }

    /**
     * 最近核查记录：先查记录，再按 plotId 批量回查地块。
     */
    private List<Map<String, Object>> buildRecentRecords(boolean farmer, Long farmerId) {
        LambdaQueryWrapper<VerifyRecord> q = new LambdaQueryWrapper<VerifyRecord>()
                .orderByDesc(VerifyRecord::getId).last("limit 6");
        if (farmer) {
            q.inSql(VerifyRecord::getPlotId, "select id from plot where farmer_id=" + farmerId + " and is_deleted=0");
        }
        List<VerifyRecord> records = recordMapper.selectList(q);
        Map<Long, Plot> plots = batchPlots(records.stream().map(VerifyRecord::getPlotId).collect(Collectors.toSet()));
        List<Map<String, Object>> list = new ArrayList<>();
        for (VerifyRecord r : records) {
            Plot p = plots.get(r.getPlotId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("measuredArea", r.getMeasuredArea());
            m.put("diffRate", r.getDiffRate());
            m.put("isAbnormal", r.getIsAbnormal());
            m.put("verifyDate", r.getVerifyDate());
            list.add(m);
        }
        return list;
    }

    /**
     * 最近工单：先查工单，再按 plotId 批量回查地块。
     */
    private List<Map<String, Object>> buildRecentTickets(boolean farmer, Long farmerId) {
        LambdaQueryWrapper<FeedbackTicket> q = new LambdaQueryWrapper<FeedbackTicket>()
                .orderByDesc(FeedbackTicket::getId).last("limit 5");
        if (farmer) q.eq(FeedbackTicket::getFarmerId, farmerId);
        List<FeedbackTicket> tickets = ticketMapper.selectList(q);
        Map<Long, Plot> plots = batchPlots(tickets.stream().map(FeedbackTicket::getPlotId).collect(Collectors.toSet()));
        List<Map<String, Object>> list = new ArrayList<>();
        for (FeedbackTicket t : tickets) {
            Plot p = plots.get(t.getPlotId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("ticketCode", t.getTicketCode());
            m.put("title", t.getTitle());
            m.put("status", t.getStatus());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("createTime", t.getCreateTime());
            list.add(m);
        }
        return list;
    }

    private Map<Long, Plot> batchPlots(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyMap();
        return plotMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(Plot::getId, p -> p));
    }

    private static long asLong(Object v) {
        return v == null ? 0L : ((Number) v).longValue();
    }

    private static BigDecimal asDecimal(Object v) {
        return v == null ? BigDecimal.ZERO : new BigDecimal(v.toString());
    }

    private static String asText(Object v, String defaultValue) {
        return v == null ? defaultValue : String.valueOf(v);
    }
}
