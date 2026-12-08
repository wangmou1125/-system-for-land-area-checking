package com.land.landcheck.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.land.landcheck.common.BizException;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Polygon;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 几何与面积工具单元测试。
 *
 * <p>覆盖面积公式、坐标文本解析、闭合处理与非法输入，作为面积核算口径的回归保障。</p>
 */
class GeoUtilTest {

    /** 0.001° 经纬度在 42°N 附近约 82.7m × 111.1m，面积约 13.81 亩（允许公式近似误差） */
    private static final double DELTA = 0.05;

    @Test
    void areaMuOfKnownSquare() {
        List<double[]> ring = List.of(
                new double[]{121.0000, 42.0000},
                new double[]{121.0010, 42.0000},
                new double[]{121.0010, 42.0010},
                new double[]{121.0000, 42.0010},
                new double[]{121.0000, 42.0000});
        assertEquals(13.81, GeoUtil.areaMu(ring), DELTA);
    }

    @Test
    void parseCoordTextAcceptsChinesePunctuationAndClosesRing() {
        List<double[]> ring = GeoUtil.parseCoordText("121.0，42.0；121.001，42.0；121.001，42.001；121.0，42.001");
        assertEquals(5, ring.size());
        assertEquals(ring.get(0)[0], ring.get(4)[0], 1e-9);
        assertEquals(ring.get(0)[1], ring.get(4)[1], 1e-9);
        assertEquals(13.81, GeoUtil.areaMu(ring), DELTA);
    }

    @Test
    void parseCoordTextRejectsTooFewPoints() {
        assertThrows(BizException.class, () -> GeoUtil.parseCoordText("121.0,42.0;121.001,42.0"));
    }

    @Test
    void multiPolygonAreaIsSumOfParts() throws Exception {
        String geojson = "{\"type\":\"MultiPolygon\",\"coordinates\":["
                + "[[[121.19,42.27],[121.191,42.27],[121.191,42.271],[121.19,42.271],[121.19,42.27]]],"
                + "[[[121.192,42.27],[121.193,42.27],[121.193,42.271],[121.192,42.271],[121.192,42.27]]]]}";
        Geometry geometry = GeoUtil.parseGeometry(geojson);
        assertTrue(geometry instanceof MultiPolygon);
        assertEquals(27.51, GeoUtil.areaMu(geometry), 0.1);
        assertEquals(2, GeoUtil.outerRings(geometry).size());
        assertEquals("MultiPolygon", new ObjectMapper().readTree(GeoUtil.toGeoJson(geometry)).path("type").asText());
    }

    @Test
    void polygonWithHoleSubtractsHole() {
        String geojson = "{\"type\":\"Polygon\",\"coordinates\":["
                + "[[121.20,42.27],[121.202,42.27],[121.202,42.272],[121.20,42.272],[121.20,42.27]],"
                + "[[121.2005,42.2705],[121.2015,42.2705],[121.2015,42.2715],[121.2005,42.2715],[121.2005,42.2705]]]}";
        Geometry geometry = GeoUtil.parseGeometry(geojson);
        assertTrue(geometry instanceof Polygon);
        assertEquals(1, ((Polygon) geometry).getNumInteriorRing());
        assertEquals(41.26, GeoUtil.areaMu(geometry), 0.1);
    }

    @Test
    void parseRingRejectsNonPolygon() {
        String geojson = "{\"type\":\"Point\",\"coordinates\":[121.0,42.0]}";
        assertThrows(BizException.class, () -> GeoUtil.parseRing(geojson));
    }

    @Test
    void parseRingAcceptsPolygonAndClosesIt() {
        String geojson = "{\"type\":\"Polygon\",\"coordinates\":[[[121.0,42.0],[121.001,42.0],[121.001,42.001],[121.0,42.001]]]}";
        List<double[]> ring = GeoUtil.parseRing(geojson);
        assertEquals(5, ring.size());
        assertEquals(13.81, GeoUtil.areaMu(ring), DELTA);
    }
}
