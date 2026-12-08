package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.entity.Inspector;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.VerifyRecord;
import com.land.landcheck.mapper.InspectorMapper;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.mapper.VerifyRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 核查台账与村级报告导出服务。
 *
 * <p>后端只负责按筛选条件查询数据并记录审计日志，Excel 由前端 SheetJS 生成，
 * PDF 使用浏览器打印（可另存为 PDF），避免引入体积较大的服务端文档库。</p>
 */
@Service
@RequiredArgsConstructor
public class ExportService {

    private static final int MAX_ROWS = 20000;

    private final PlotMapper plotMapper;
    private final VerifyRecordMapper recordMapper;
    private final InspectorMapper inspectorMapper;
    private final LogService logService;

    /**
     * 核查台账数据：按关键字、异常标记、村组筛选核查记录，并返回汇总。
     */
    public Map<String, Object> ledger(String keyword, Integer abnormal, String village) {
        LambdaQueryWrapper<Plot> pq = new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0);
        if (keyword != null && !keyword.isBlank()) {
            pq.and(w -> w.like(Plot::getPlotCode, keyword).or().like(Plot::getOwnerName, keyword));
        }
        if (village != null && !village.isBlank()) {
            pq.eq(Plot::getVillageGroup, village);
        }
        List<Plot> plots = plotMapper.selectList(pq);
        Map<Long, Plot> plotMap = plots.stream().collect(Collectors.toMap(Plot::getId, p -> p));
        if (plots.isEmpty()) {
            logService.record("数据导出", "导出核查台账（无数据）", "GET", filterText(keyword, abnormal, village));
            return emptyResult();
        }

        Set<Long> plotIds = plotMap.keySet();
        LambdaQueryWrapper<VerifyRecord> rq = new LambdaQueryWrapper<VerifyRecord>()
                .in(VerifyRecord::getPlotId, plotIds)
                .orderByDesc(VerifyRecord::getId)
                .last("limit " + MAX_ROWS);
        if (abnormal != null) rq.eq(VerifyRecord::getIsAbnormal, abnormal);
        List<VerifyRecord> records = recordMapper.selectList(rq);

        Set<Long> inspectorIds = records.stream().map(VerifyRecord::getInspectorId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> inspectorNames = new HashMap<>();
        if (!inspectorIds.isEmpty()) {
            for (Inspector i : inspectorMapper.selectBatchIds(inspectorIds)) inspectorNames.put(i.getId(), i.getInspectorName());
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal totalConfirm = BigDecimal.ZERO;
        BigDecimal totalMeasured = BigDecimal.ZERO;
        BigDecimal totalAbsRate = BigDecimal.ZERO;
        int abnormalCount = 0;
        int rateCount = 0;
        for (VerifyRecord r : records) {
            Plot p = plotMap.get(r.getPlotId());
            if (p == null) continue;
            if (r.getConfirmArea() != null) totalConfirm = totalConfirm.add(r.getConfirmArea());
            if (r.getMeasuredArea() != null) totalMeasured = totalMeasured.add(r.getMeasuredArea());
            if (r.getDiffRate() != null) {
                totalAbsRate = totalAbsRate.add(r.getDiffRate().abs());
                rateCount++;
            }
            if (r.getIsAbnormal() != null && r.getIsAbnormal() == 1) abnormalCount++;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("plotCode", p.getPlotCode());
            m.put("ownerName", p.getOwnerName());
            m.put("villageGroup", p.getVillageGroup());
            m.put("landType", p.getLandType());
            m.put("confirmArea", r.getConfirmArea());
            m.put("measuredArea", r.getMeasuredArea());
            m.put("diffArea", r.getDiffArea());
            m.put("diffRate", r.getDiffRate());
            m.put("isAbnormal", r.getIsAbnormal() != null && r.getIsAbnormal() == 1 ? "面积异常" : "面积一致");
            m.put("inspectorName", inspectorNames.getOrDefault(r.getInspectorId(), ""));
            m.put("verifyDate", r.getVerifyDate());
            m.put("conclusion", r.getConclusion());
            rows.add(m);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("recordCount", rows.size());
        summary.put("abnormalCount", abnormalCount);
        summary.put("plotCount", plotIds.size());
        summary.put("totalConfirmArea", totalConfirm.setScale(2, RoundingMode.HALF_UP));
        summary.put("totalMeasuredArea", totalMeasured.setScale(2, RoundingMode.HALF_UP));
        summary.put("avgDiffRate", rateCount == 0 ? BigDecimal.ZERO
                : totalAbsRate.divide(BigDecimal.valueOf(rateCount), 2, RoundingMode.HALF_UP));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("summary", summary);
        result.put("generatedAt", LocalDateTime.now());
        result.put("filters", filterText(keyword, abnormal, village));
        logService.record("数据导出", "导出核查台账", "GET", filterText(keyword, abnormal, village));
        return result;
    }

    /**
     * 村级核查报告：统计指标 + 重点异常地块，供前端打印为 PDF。
     */
    public Map<String, Object> villageReport(String village) {
        LambdaQueryWrapper<Plot> pq = new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0);
        if (village != null && !village.isBlank()) pq.eq(Plot::getVillageGroup, village);
        List<Plot> plots = plotMapper.selectList(pq);

        long normal = plots.stream().filter(p -> "NORMAL".equals(p.getAreaStatus())).count();
        long abnormal = plots.stream().filter(p -> "ABNORMAL".equals(p.getAreaStatus())).count();
        long unmeasured = plots.stream().filter(p -> "UNMEASURED".equals(p.getAreaStatus())).count();
        long overlap = plots.stream().filter(p -> p.getOverlapFlag() != null && p.getOverlapFlag() == 1).count();
        BigDecimal confirm = plots.stream().map(Plot::getConfirmArea).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal measured = plots.stream().map(Plot::getMeasuredArea).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

        long recordCount = 0;
        long abnormalRecordCount = 0;
        if (!plots.isEmpty()) {
            Set<Long> ids = plots.stream().map(Plot::getId).collect(Collectors.toSet());
            recordCount = recordMapper.selectCount(new LambdaQueryWrapper<VerifyRecord>().in(VerifyRecord::getPlotId, ids));
            abnormalRecordCount = recordMapper.selectCount(new LambdaQueryWrapper<VerifyRecord>()
                    .in(VerifyRecord::getPlotId, ids).eq(VerifyRecord::getIsAbnormal, 1));
        }

        List<Map<String, Object>> topAbnormal = plots.stream()
                .filter(p -> "ABNORMAL".equals(p.getAreaStatus()))
                .sorted((a, b) -> {
                    BigDecimal ra = a.getDiffRate() == null ? BigDecimal.ZERO : a.getDiffRate().abs();
                    BigDecimal rb = b.getDiffRate() == null ? BigDecimal.ZERO : b.getDiffRate().abs();
                    return rb.compareTo(ra);
                })
                .limit(10)
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("plotCode", p.getPlotCode());
                    m.put("ownerName", p.getOwnerName());
                    m.put("villageGroup", p.getVillageGroup());
                    m.put("confirmArea", p.getConfirmArea());
                    m.put("measuredArea", p.getMeasuredArea());
                    m.put("diffRate", p.getDiffRate());
                    return m;
                })
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("village", village == null || village.isBlank() ? "全部村组" : village);
        result.put("generatedAt", LocalDateTime.now());
        result.put("plotCount", plots.size());
        result.put("normalCount", normal);
        result.put("abnormalCount", abnormal);
        result.put("unmeasuredCount", unmeasured);
        result.put("overlapCount", overlap);
        result.put("recordCount", recordCount);
        result.put("abnormalRecordCount", abnormalRecordCount);
        result.put("totalConfirmArea", confirm.setScale(2, RoundingMode.HALF_UP));
        result.put("totalMeasuredArea", measured.setScale(2, RoundingMode.HALF_UP));
        result.put("topAbnormal", topAbnormal);
        logService.record("数据导出", "导出村级核查报告", "GET", "village=" + result.get("village"));
        return result;
    }

    private Map<String, Object> emptyResult() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", List.of());
        result.put("summary", Map.of("recordCount", 0, "abnormalCount", 0, "plotCount", 0,
                "totalConfirmArea", BigDecimal.ZERO, "totalMeasuredArea", BigDecimal.ZERO, "avgDiffRate", BigDecimal.ZERO));
        result.put("generatedAt", LocalDateTime.now());
        return result;
    }

    private String filterText(String keyword, Integer abnormal, String village) {
        return "keyword=" + (keyword == null ? "" : keyword)
                + ", abnormal=" + (abnormal == null ? "全部" : abnormal)
                + ", village=" + (village == null ? "全部" : village);
    }
}
