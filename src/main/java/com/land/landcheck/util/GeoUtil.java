package com.land.landcheck.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.land.landcheck.common.BizException;

import java.util.ArrayList;
import java.util.List;

public final class GeoUtil {
    private static final double R = 6378137.0;
    private static final double MU = 666.6666667;

    private GeoUtil() {
    }

    public static List<double[]> parseRing(JsonNode geometry) {
        if (geometry == null || geometry.isNull()) throw new BizException("地块缺少几何数据");
        String type = geometry.path("type").asText();
        JsonNode coords = geometry.path("coordinates");
        if ("MultiPolygon".equals(type)) {
            if (!coords.isArray() || coords.isEmpty()) throw new BizException("地块几何数据为空");
            coords = coords.get(0);
        } else if (!"Polygon".equals(type)) {
            throw new BizException("仅支持 Polygon 类型的地块");
        }
        if (!coords.isArray() || coords.isEmpty() || !coords.get(0).isArray()) throw new BizException("地块坐标格式不正确");
        JsonNode ringNode = coords.get(0);
        List<double[]> ring = new ArrayList<>();
        for (JsonNode p : ringNode) {
            if (!p.isArray() || p.size() < 2) throw new BizException("拐点坐标格式不正确");
            ring.add(new double[]{p.get(0).asDouble(), p.get(1).asDouble()});
        }
        return normalize(ring);
    }

    public static List<double[]> parseRing(String geomJson) {
        try {
            JsonNode node = new ObjectMapper().readTree(geomJson);
            return parseRing(node);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("地块几何数据无法解析");
        }
    }

    public static List<double[]> parseCoordText(String text) {
        if (text == null || text.isBlank()) throw new BizException("请填写拐点坐标");
        String cleaned = text.replace("；", ";").replace("，", ",").replace("；", ";");
        List<double[]> ring = new ArrayList<>();
        for (String line : cleaned.split("[;\\n\\r]+")) {
            String s = line.trim().replaceAll("^\\[|]$", "");
            if (s.isEmpty()) continue;
            String[] parts = s.split("[,\\s]+");
            if (parts.length < 2) continue;
            try {
                double lng = Double.parseDouble(parts[0]);
                double lat = Double.parseDouble(parts[1]);
                if (lng < -180 || lng > 180 || lat < -90 || lat > 90) throw new BizException("坐标超出经纬度范围：" + s);
                ring.add(new double[]{lng, lat});
            } catch (NumberFormatException e) {
                throw new BizException("坐标格式不正确：" + s);
            }
        }
        return normalize(ring);
    }

    private static List<double[]> normalize(List<double[]> ring) {
        if (ring.size() < 3) throw new BizException("地块至少需要 3 个拐点");
        double[] first = ring.get(0);
        double[] last = ring.get(ring.size() - 1);
        if (first[0] != last[0] || first[1] != last[1]) ring.add(new double[]{first[0], first[1]});
        return ring;
    }

    public static double areaMu(List<double[]> ring) {
        double sum = 0;
        for (int i = 0; i < ring.size() - 1; i++) {
            double[] p1 = ring.get(i);
            double[] p2 = ring.get(i + 1);
            sum += (p2[0] - p1[0]) * Math.PI / 180 * (2 + Math.sin(p1[1] * Math.PI / 180) + Math.sin(p2[1] * Math.PI / 180));
        }
        return Math.abs(sum * R * R / 2) / MU;
    }

    public static double[] center(List<double[]> ring) {
        double minX = 999, maxX = -999, minY = 999, maxY = -999;
        for (double[] p : ring) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]);
            maxY = Math.max(maxY, p[1]);
        }
        return new double[]{(minX + maxX) / 2, (minY + maxY) / 2};
    }

    public static String toGeoJson(List<double[]> ring) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode geometry = mapper.createObjectNode();
        geometry.put("type", "Polygon");
        ArrayNode rings = mapper.createArrayNode();
        ArrayNode points = mapper.createArrayNode();
        for (double[] p : ring) {
            ArrayNode point = mapper.createArrayNode();
            point.add(p[0]);
            point.add(p[1]);
            points.add(point);
        }
        rings.add(points);
        geometry.set("coordinates", rings);
        return geometry.toString();
    }

    public static String ringToText(List<double[]> ring) {
        StringBuilder sb = new StringBuilder();
        for (double[] p : ring) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(String.format("%.8f,%.8f", p[0], p[1]));
        }
        return sb.toString();
    }
}
