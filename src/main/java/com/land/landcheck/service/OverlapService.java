package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.index.strtree.STRtree;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * 地块空间重叠检测服务。
 *
 * <p>把 GeoJSON 拐点转成 JTS 多边形，用 STRtree 空间索引找出包围盒相交的候选对，
 * 再做精确求交：重叠面积不小于 5 ㎡，或重叠面积占较小地块比例不低于 0.2%，
 * 即判定为冲突。检测结果写回 {@code plot.overlap_flag} 与 {@code overlap_info}，
 * 供“一张图”高亮和列表筛选使用。</p>
 */
@Service
@RequiredArgsConstructor
public class OverlapService {
    private static final GeometryFactory GF = new GeometryFactory();
    private static final double MIN_OVERLAP_M2 = 5.0;
    private static final double MIN_RATIO = 0.2;

    private final PlotMapper plotMapper;

    /**
     * 查询当前已被标记为重叠冲突的地块（只读，不触发检测）。
     *
     * @return 冲突地块的基础信息与冲突说明
     */
    public List<Map<String, Object>> listMarked() {
        List<Plot> plots = plotMapper.selectList(new LambdaQueryWrapper<Plot>()
                .eq(Plot::getIsDeleted, 0)
                .eq(Plot::getOverlapFlag, 1)
                .orderByDesc(Plot::getId));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Plot p : plots) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("plotCode", p.getPlotCode());
            m.put("ownerName", p.getOwnerName());
            m.put("villageGroup", p.getVillageGroup());
            m.put("overlapInfo", p.getOverlapInfo());
            list.add(m);
        }
        return list;
    }

    /**
     * 执行全量重叠检测并回写地块标记。
     *
     * <p>步骤：读取全部未删除地块 → 解析几何（无效面用 buffer(0) 修复）
     * → 建立 STRtree 空间索引 → 查询候选对并精确求交
     * → 换算重叠面积与占比 → 回写标记 → 返回冲突地块对列表。</p>
     *
     * @return 按重叠面积从大到小排序的冲突地块对
     */
    @Transactional
    public List<Map<String, Object>> detect() {
        List<Plot> plots = plotMapper.selectList(new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0));
        Map<Long, Plot> plotById = new HashMap<>();
        Map<Long, Geometry> geoms = new LinkedHashMap<>();
        Map<Long, Double> areas = new HashMap<>();
        for (Plot p : plots) {
            try {
                Geometry g = toGeometry(p.getGeom());
                if (g != null && !g.isEmpty()) {
                    if (!g.isValid()) g = g.buffer(0);
                    geoms.put(p.getId(), g);
                    plotById.put(p.getId(), p);
                    areas.put(p.getId(), GeoUtil.areaMu(GeoUtil.parseRing(p.getGeom())) * 666.6666667);
                }
            } catch (Exception ignored) {
                // 单块几何损坏不影响其他地块检测
            }
        }

        // 用包围盒建立 R 树索引，把两两比较降为“候选对 + 精确求交”
        STRtree index = new STRtree();
        for (Map.Entry<Long, Geometry> entry : geoms.entrySet()) {
            index.insert(entry.getValue().getEnvelopeInternal(), entry.getKey());
        }
        index.build();

        Map<Long, List<String>> infos = new HashMap<>();
        Map<Long, Double> maxRatios = new HashMap<>();
        List<Map<String, Object>> pairs = new ArrayList<>();
        for (Map.Entry<Long, Geometry> entry : geoms.entrySet()) {
            Long ia = entry.getKey();
            Geometry ga = entry.getValue();
            @SuppressWarnings("unchecked")
            List<Long> candidates = index.query(ga.getEnvelopeInternal());
            for (Long ib : candidates) {
                // 只处理 id 较大的一侧，避免同一对地块重复计算
                if (ib <= ia) continue;
                Geometry gb = geoms.get(ib);
                if (gb == null) continue;
                Geometry inter;
                try {
                    inter = ga.intersection(gb);
                } catch (Exception e) {
                    continue;
                }
                double deg2 = inter.getArea();
                if (deg2 <= 0) continue;
                Coordinate c = inter.getCentroid().getCoordinate();
                // 将“平方度”换算为平方米：按重叠区中心纬度做余弦修正
                double m2 = deg2 * (111319.49 * Math.cos(Math.toRadians(c.y))) * 110540.0;
                double minArea = Math.min(areas.getOrDefault(ia, 0.0), areas.getOrDefault(ib, 0.0));
                double ratio = minArea <= 0 ? 0 : m2 / minArea * 100;
                // 面积极小且占比极低的擦边重叠忽略不计
                if (m2 < MIN_OVERLAP_M2 && ratio < MIN_RATIO) continue;

                Plot a = plotById.get(ia);
                Plot b = plotById.get(ib);
                if (a == null || b == null) continue;
                String areaText = BigDecimal.valueOf(m2).setScale(1, RoundingMode.HALF_UP).toPlainString();
                String ratioText = BigDecimal.valueOf(ratio).setScale(2, RoundingMode.HALF_UP).toPlainString();
                infos.computeIfAbsent(ia, k -> new ArrayList<>()).add("与 " + b.getPlotCode() + "(" + b.getOwnerName() + ") 重叠约 " + areaText + " ㎡，占本块 " + ratioText + "%");
                infos.computeIfAbsent(ib, k -> new ArrayList<>()).add("与 " + a.getPlotCode() + "(" + a.getOwnerName() + ") 重叠约 " + areaText + " ㎡，占本块 " + ratioText + "%");
                maxRatios.merge(ia, ratio, Math::max);
                maxRatios.merge(ib, ratio, Math::max);

                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put("plotAId", ia);
                pair.put("plotACode", a.getPlotCode());
                pair.put("plotAOwner", a.getOwnerName());
                pair.put("plotBId", ib);
                pair.put("plotBCode", b.getPlotCode());
                pair.put("plotBOwner", b.getOwnerName());
                pair.put("overlapArea", BigDecimal.valueOf(m2).setScale(1, RoundingMode.HALF_UP));
                pair.put("overlapRatio", BigDecimal.valueOf(ratio).setScale(2, RoundingMode.HALF_UP));
                pair.put("geometry", inter.toString());
                pairs.add(pair);
            }
        }

        // 只更新标记发生变化的地块，减少无谓写库
        for (Plot p : plots) {
            List<String> info = infos.get(p.getId());
            int flag = info == null ? 0 : 1;
            String text = info == null ? null : String.join("；", info);
            if (text != null && text.length() > 480) text = text.substring(0, 480);
            if (!Objects.equals(p.getOverlapFlag(), flag) || !Objects.equals(p.getOverlapInfo(), text)) {
                p.setOverlapFlag(flag);
                p.setOverlapInfo(text);
                plotMapper.updateById(p);
            }
        }
        // 冲突对按重叠面积降序，便于前端优先展示严重问题
        pairs.sort((x, y) -> ((BigDecimal) y.get("overlapArea")).compareTo((BigDecimal) x.get("overlapArea")));
        return pairs;
    }

    /**
     * 将数据库中的 GeoJSON 字符串转为 JTS 多边形。
     *
     * <p>当前只取外环坐标，MultiPolygon 与内环（洞）尚未参与计算，
     * 属于后续需要完善的点。</p>
     */
    private Geometry toGeometry(String geomJson) {
        List<double[]> ring = GeoUtil.parseRing(geomJson);
        Coordinate[] coords = new Coordinate[ring.size()];
        for (int i = 0; i < ring.size(); i++) coords[i] = new Coordinate(ring.get(i)[0], ring.get(i)[1]);
        Polygon polygon = GF.createPolygon(coords);
        return polygon;
    }
}
