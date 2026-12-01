package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OverlapService {
    private static final GeometryFactory GF = new GeometryFactory();
    private static final double MIN_OVERLAP_M2 = 5.0;
    private static final double MIN_RATIO = 0.2;

    private final PlotMapper plotMapper;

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
                double m2 = deg2 * (111319.49 * Math.cos(Math.toRadians(c.y))) * 110540.0;
                double minArea = Math.min(areas.getOrDefault(ia, 0.0), areas.getOrDefault(ib, 0.0));
                double ratio = minArea <= 0 ? 0 : m2 / minArea * 100;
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
        pairs.sort((x, y) -> ((BigDecimal) y.get("overlapArea")).compareTo((BigDecimal) x.get("overlapArea")));
        return pairs;
    }

    private Geometry toGeometry(String geomJson) {
        List<double[]> ring = GeoUtil.parseRing(geomJson);
        Coordinate[] coords = new Coordinate[ring.size()];
        for (int i = 0; i < ring.size(); i++) coords[i] = new Coordinate(ring.get(i)[0], ring.get(i)[1]);
        Polygon polygon = GF.createPolygon(coords);
        return polygon;
    }
}
