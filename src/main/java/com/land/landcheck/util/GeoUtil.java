package com.land.landcheck.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.land.landcheck.common.BizException;

import java.util.ArrayList;
import java.util.List;

/**
 * 地块几何与面积计算工具。
 *
 * <p>系统内部统一用 GeoJSON（经纬度）保存地块边界，本类负责在 GeoJSON、
 * 拐点坐标文本与球面面积之间转换，是所有面积口径的唯一来源。</p>
 *
 * <p>面积采用球面多边形公式：按纬度带对经度差积分，再乘地球半径平方，
 * 最后除以 666.6667 换算为亩。在乡镇尺度上与投影面积误差通常小于 0.1%，
 * 跨纬度大范围数据则应改用高斯-克吕格等投影面积。</p>
 */
public final class GeoUtil {

    /**
     * WGS84 长半轴（米）
     */
    private static final double R = 6378137.0;

    /** 1 亩 = 666.6667 平方米 */
    private static final double MU = 666.6666667;

    private GeoUtil() {
    }

    /**
     * 从 GeoJSON 几何对象解析外环拐点。
     *
     * <p>当前仅支持单外环 Polygon；MultiPolygon 与内环（洞）会被明确拒绝，
     * 避免静默截断导致面积错误。完整的多部件支持需要配套的几何存储改造。</p>
     *
     * @param geometry GeoJSON geometry 节点
     * @return 已闭合的拐点数组，每个元素为 [经度, 纬度]
     */
    public static List<double[]> parseRing(JsonNode geometry) {
        if (geometry == null || geometry.isNull()) throw new BizException("地块缺少几何数据");
        String type = geometry.path("type").asText();
        JsonNode coords = geometry.path("coordinates");
        if ("MultiPolygon".equals(type)) {
            if (!coords.isArray() || coords.isEmpty()) throw new BizException("地块几何数据为空");
            if (coords.size() > 1) {
                throw new BizException("暂不支持多部件地块（MultiPolygon），请拆分为多个地块后导入");
            }
            coords = coords.get(0);
        } else if (!"Polygon".equals(type)) {
            throw new BizException("仅支持 Polygon 类型的地块");
        }
        if (coords.size() > 1) {
            throw new BizException("暂不支持带内环（洞）的地块，请先拆分");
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

    /**
     * 从 GeoJSON 字符串解析外环拐点，解析失败统一转换为业务异常。
     */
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

    /**
     * 解析用户手工输入的拐点坐标文本。
     *
     * <p>支持中英文逗号/分号、空格与换行分隔，每行格式为“经度,纬度”；
     * 自动去除首尾方括号并校验经纬度范围。</p>
     */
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

    /**
     * 校验拐点数量并闭合多边形（首尾点相同）。
     *
     * <p>仅做闭合，不去重、不检查自相交，重复点或自相交面会原样保留。</p>
     */
    private static List<double[]> normalize(List<double[]> ring) {
        if (ring.size() < 3) throw new BizException("地块至少需要 3 个拐点");
        double[] first = ring.get(0);
        double[] last = ring.get(ring.size() - 1);
        if (first[0] != last[0] || first[1] != last[1]) ring.add(new double[]{first[0], first[1]});
        return ring;
    }

    /**
     * 计算球面多边形面积并换算为亩。
     *
     * <p>对每一段边累加 {@code Δλ·(2 + sinφ1 + sinφ2)}，再乘 R²/2；
     * 取绝对值以兼容顺时针与逆时针两种点序。</p>
     *
     * @param ring 已闭合的拐点数组
     * @return 面积（亩）
     */
    public static double areaMu(List<double[]> ring) {
        double sum = 0;
        for (int i = 0; i < ring.size() - 1; i++) {
            double[] p1 = ring.get(i);
            double[] p2 = ring.get(i + 1);
            sum += (p2[0] - p1[0]) * Math.PI / 180 * (2 + Math.sin(p1[1] * Math.PI / 180) + Math.sin(p2[1] * Math.PI / 180));
        }
        return Math.abs(sum * R * R / 2) / MU;
    }

    /**
     * 计算外接矩形中心点，用作地图定位。
     *
     * <p>注意这不是几何质心：凹多边形时中心点可能落在地块外部。</p>
     */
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

    /**
     * 把拐点数组序列化为 GeoJSON Polygon 字符串（始终输出单外环）。
     */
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

    /**
     * 把拐点数组格式化为“经度,纬度”多行文本，保留 8 位小数，便于人工核对。
     */
    public static String ringToText(List<double[]> ring) {
        StringBuilder sb = new StringBuilder();
        for (double[] p : ring) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(String.format("%.8f,%.8f", p[0], p[1]));
        }
        return sb.toString();
    }
}
