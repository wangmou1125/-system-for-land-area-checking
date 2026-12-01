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
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * 地块空间重叠检测服务。
 *
 * <p>把 GeoJSON 拐点转成 JTS 多边形后两两求交，判断相邻地块是否越界：
 * 重叠面积不小于 5 ㎡，或重叠面积占较小地块比例不低于 0.2%，即判定为冲突。
 * 检测结果写回 {@code plot.overlap_flag} 与 {@code overlap_info}，
 * 供“一张图”高亮和列表筛选使用。</p>
 *
 * <p>注意：当前实现为全量两两比较（O(n²)），地块数量增大时应改为
 * STRtree 空间索引或数据库空间查询。</p>
 */
@Service
@RequiredArgsConstructor
public class OverlapService {
    private static final GeometryFactory GF = new GeometryFactory();
    private static final double MIN_OVERLAP_M2 = 5.0;
    private static final double MIN_RATIO = 0.2;

    private final PlotMapper plotMapper;

    /**
     * 执行全量重叠检测并回写地块标记。
     *
     * <p>步骤：读取全部未删除地块 → 解析几何（无效面用 buffer(0) 修复）
     * → 按包围盒粗筛 → JTS 精确求交 → 换算重叠面积与占比
     * → 回写标记 → 返回冲突地块对列表。</p>
     *
     * @return 按重叠面积从大到小排序的冲突地块对
     */
    public List<Map<String, Object>> detect() {
        List<Plot> plots = plotMapper.selectList(new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0));
        Map<Long, Geometry> geoms = new LinkedHashMap<>();
        Map<Long, Double> areas = new HashMap<>();
        for (Plot p : plots) {
            try {
                Geometry g = toGeometry(p.getGeom());
                if (g != null && !g.isEmpty()) {
                    if (!g.isValid()) g = g.buffer(0);
                    geoms.put(p.getId(), g);
                    areas.put(p.getId(), GeoUtil.areaMu(GeoUtil.parseRing(p.getGeom())) * 666.6666667);
                }
            } catch (Exception ignored) {
            }
        }
        Map<Long, List<String>> infos = new HashMap<>();
        Map<Long, Double> maxRatios = new HashMap<>();
        List<Map<String, Object>> pairs = new ArrayList<>();
        List<Long> ids = new ArrayList<>(geoms.keySet());
        // 两两组合，先用包围盒快速排除不可能相交的地块
        for (int i = 0; i < ids.size(); i++) {
            for (int j = i + 1; j < ids.size(); j++) {
                Long ia = ids.get(i), ib = ids.get(j);
                Geometry ga = geoms.get(ia), gb = geoms.get(ib);
                if (!ga.getEnvelopeInternal().intersects(gb.getEnvelopeInternal())) continue;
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

                Plot a = plots.stream().filter(p -> p.getId().equals(ia)).findFirst().orElse(null);
                Plot b = plots.stream().filter(p -> p.getId().equals(ib)).findFirst().orElse(null);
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
