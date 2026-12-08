package com.land.landcheck.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.land.landcheck.common.BizException;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;

import java.util.ArrayList;
import java.util.List;

/**
 * 地块几何与面积计算工具。
 *
 * <p>系统内部统一用 GeoJSON（经纬度）保存地块边界，本类负责在 GeoJSON、
 * 拐点坐标文本与球面面积之间转换，是所有面积口径的唯一来源。</p>
 *
 * <p>支持 Polygon（含内环/洞）与 MultiPolygon。面积采用球面多边形公式：
 * 外环面积减去内环面积，多部件逐面累加；在乡镇尺度上与投影面积误差通常小于 0.1%，
 * 跨纬度大范围数据则应改用高斯-克吕格等投影面积。</p>
 */
public final class GeoUtil {

    /**
     * WGS84 长半轴（米）
     */
    private static final double R = 6378137.0;

    /** 1 亩 = 666.6667 平方米 */
    private static final double MU = 666.6666667;

    private static final GeometryFactory GF = new GeometryFactory();

    private GeoUtil() {
    }

    /**
     * 解析完整 GeoJSON 几何：Polygon（含内环）或 MultiPolygon。
     */
    public static Geometry parseGeometry(JsonNode geometry) {
        if (geometry == null || geometry.isNull()) throw new BizException("地块缺少几何数据");
        String type = geometry.path("type").asText();
        JsonNode coords = geometry.path("coordinates");
        if ("Polygon".equals(type)) {
            return polygon(coords);
        }
        if ("MultiPolygon".equals(type)) {
            if (!coords.isArray() || coords.isEmpty()) throw new BizException("地块几何数据为空");
            List<Polygon> polygons = new ArrayList<>();
            for (JsonNode polygonNode : coords) {
                polygons.add(polygon(polygonNode));
            }
            return GF.createMultiPolygon(polygons.toArray(new Polygon[0]));
        }
        throw new BizException("仅支持 Polygon 或 MultiPolygon 类型的地块");
    }

    /**
     * 从 GeoJSON 字符串解析完整几何。
     */
    public static Geometry parseGeometry(String geomJson) {
        try {
            return parseGeometry(new ObjectMapper().readTree(geomJson));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("地块几何数据无法解析");
        }
    }

    /**
     * 从 GeoJSON 几何对象解析单外环拐点（仅用于单面编辑场景）。
     *
     * <p>多部件或带洞地块请使用 {@link #parseGeometry(JsonNode)}。</p>
     */
    public static List<double[]> parseRing(JsonNode geometry) {
        Geometry g = parseGeometry(geometry);
        if (!(g instanceof Polygon polygon) || polygon.getNumInteriorRing() > 0) {
            throw new BizException("多部件或带洞地块请使用完整几何");
        }
        return ringToList(polygon.getExteriorRing());
    }

    /**
     * 从 GeoJSON 字符串解析单外环拐点，解析失败统一转换为业务异常。
     */
    public static List<double[]> parseRing(String geomJson) {
        try {
            return parseRing(new ObjectMapper().readTree(geomJson));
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
     * 由单外环拐点构造 JTS 多边形。
     */
    public static Geometry polygonFromRing(List<double[]> ring) {
        return GF.createPolygon(toLinearRing(normalize(ring)));
    }

    /**
     * 提取所有外环（Polygon 一个、MultiPolygon 多个），用于拐点表存储。
     */
    public static List<List<double[]>> outerRings(Geometry geometry) {
        List<List<double[]>> rings = new ArrayList<>();
        if (geometry instanceof Polygon polygon) {
            rings.add(ringToList(polygon.getExteriorRing()));
        } else if (geometry instanceof MultiPolygon multi) {
            for (int i = 0; i < multi.getNumGeometries(); i++) {
                Polygon polygon = (Polygon) multi.getGeometryN(i);
                rings.add(ringToList(polygon.getExteriorRing()));
            }
        } else {
            throw new BizException("仅支持 Polygon 或 MultiPolygon 类型的地块");
        }
        return rings;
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
     * 计算单环球面面积并换算为亩。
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
     * 计算完整几何面积：外环减内环，多部件累加。
     */
    public static double areaMu(Geometry geometry) {
        if (geometry == null || geometry.isEmpty()) throw new BizException("地块缺少几何数据");
        if (geometry instanceof Polygon polygon) {
            double area = areaMu(ringToList(polygon.getExteriorRing()));
            for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
                area -= areaMu(ringToList(polygon.getInteriorRingN(i)));
            }
            return Math.max(area, 0);
        }
        if (geometry instanceof MultiPolygon multi) {
            double sum = 0;
            for (int i = 0; i < multi.getNumGeometries(); i++) {
                sum += areaMu(multi.getGeometryN(i));
            }
            return sum;
        }
        throw new BizException("仅支持 Polygon 或 MultiPolygon 类型的地块");
    }

    /**
     * 计算外接矩形中心点，用作地图定位。
     */
    public static double[] center(Geometry geometry) {
        if (geometry == null || geometry.isEmpty()) throw new BizException("地块缺少几何数据");
        Coordinate c = geometry.getEnvelopeInternal().centre();
        return new double[]{c.x, c.y};
    }

    /**
     * 计算单环外接矩形中心点。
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
     * 把完整几何序列化为 GeoJSON 字符串（保留 MultiPolygon 与内环）。
     */
    public static String toGeoJson(Geometry geometry) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode node = mapper.createObjectNode();
        if (geometry instanceof Polygon polygon) {
            node.put("type", "Polygon");
            node.set("coordinates", polygonCoordinates(polygon, mapper));
        } else if (geometry instanceof MultiPolygon multi) {
            node.put("type", "MultiPolygon");
            ArrayNode polygons = mapper.createArrayNode();
            for (int i = 0; i < multi.getNumGeometries(); i++) {
                polygons.add(polygonCoordinates((Polygon) multi.getGeometryN(i), mapper));
            }
            node.set("coordinates", polygons);
        } else {
            throw new BizException("仅支持 Polygon 或 MultiPolygon 类型的地块");
        }
        return node.toString();
    }

    /**
     * 把单外环拐点数组序列化为 GeoJSON Polygon 字符串。
     */
    public static String toGeoJson(List<double[]> ring) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode geometry = mapper.createObjectNode();
        geometry.put("type", "Polygon");
        ArrayNode rings = mapper.createArrayNode();
        rings.add(ringCoordinates(ring, mapper));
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

    private static Polygon polygon(JsonNode rings) {
        if (!rings.isArray() || rings.isEmpty() || !rings.get(0).isArray()) {
            throw new BizException("地块坐标格式不正确");
        }
        LinearRing shell = toLinearRing(readRing(rings.get(0)));
        LinearRing[] holes = new LinearRing[rings.size() - 1];
        for (int i = 1; i < rings.size(); i++) {
            holes[i - 1] = toLinearRing(readRing(rings.get(i)));
        }
        return GF.createPolygon(shell, holes);
    }

    private static List<double[]> readRing(JsonNode ringNode) {
        List<double[]> ring = new ArrayList<>();
        for (JsonNode p : ringNode) {
            if (!p.isArray() || p.size() < 2) throw new BizException("拐点坐标格式不正确");
            ring.add(new double[]{p.get(0).asDouble(), p.get(1).asDouble()});
        }
        return normalize(ring);
    }

    private static LinearRing toLinearRing(List<double[]> ring) {
        if (ring.size() < 4) throw new BizException("地块至少需要 3 个拐点");
        Coordinate[] coords = new Coordinate[ring.size()];
        for (int i = 0; i < ring.size(); i++) {
            coords[i] = new Coordinate(ring.get(i)[0], ring.get(i)[1]);
        }
        return GF.createLinearRing(coords);
    }

    private static List<double[]> ringToList(LineString ring) {
        List<double[]> list = new ArrayList<>();
        for (Coordinate c : ring.getCoordinates()) {
            list.add(new double[]{c.x, c.y});
        }
        return list;
    }

    private static ArrayNode polygonCoordinates(Polygon polygon, ObjectMapper mapper) {
        ArrayNode rings = mapper.createArrayNode();
        rings.add(ringCoordinates(ringToList(polygon.getExteriorRing()), mapper));
        for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
            rings.add(ringCoordinates(ringToList(polygon.getInteriorRingN(i)), mapper));
        }
        return rings;
    }

    private static ArrayNode ringCoordinates(List<double[]> ring, ObjectMapper mapper) {
        ArrayNode points = mapper.createArrayNode();
        for (double[] p : ring) {
            ArrayNode point = mapper.createArrayNode();
            point.add(p[0]);
            point.add(p[1]);
            points.add(point);
        }
        return points;
    }
}
