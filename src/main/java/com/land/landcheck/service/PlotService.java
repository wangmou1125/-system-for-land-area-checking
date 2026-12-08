package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.BizException;
import com.land.landcheck.common.LoginUser;
import com.land.landcheck.dto.PlotSaveReq;
import com.land.landcheck.entity.*;
import com.land.landcheck.mapper.*;
import com.land.landcheck.util.CodeUtil;
import com.land.landcheck.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.locationtech.jts.geom.Geometry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 地块核心业务服务。
 *
 * <p>负责地块增删改查、GeoJSON 批量导入、拐点面积核算、权属材料与变更留痕。
 * 面积统一由 {@link com.land.landcheck.util.GeoUtil} 按球面多边形公式计算并换算为亩；
 * 实测面积与确权面积的差异率超过系统配置阈值（默认 3%）时标记为 ABNORMAL，
 * 否则为 NORMAL；从未实测的地块为 UNMEASURED。</p>
 */
@Service
@RequiredArgsConstructor
public class PlotService {
    private final PlotMapper plotMapper;
    private final PlotVertexMapper vertexMapper;
    private final PlotAttachmentMapper attachmentMapper;
    private final PlotChangeMapper changeMapper;
    private final FarmerMapper farmerMapper;
    private final RegionMapper regionMapper;
    private final VerifyRecordMapper recordMapper;
    private final InspectorMapper inspectorMapper;
    private final FileInfoMapper fileInfoMapper;
    private final AreaCheckBatchMapper batchMapper;
    private final FileService fileService;
    private final ConfigService configService;
    private final LogService logService;
    private final OverlapService overlapService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 分页查询地块；FARMER 角色只能看到本人名下地块，其他角色可查看全部。
     */
    public Page<Plot> page(int pageNum, int pageSize, String keyword, String village, String landType, String areaStatus) {
        LambdaQueryWrapper<Plot> q = new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0);
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole())) {
            q.eq(Plot::getFarmerId, user.getFarmerId());
        }
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(Plot::getPlotCode, keyword).or().like(Plot::getOwnerName, keyword).or().like(Plot::getOwnerPhone, keyword));
        }
        if (village != null && !village.isBlank()) q.eq(Plot::getVillageGroup, village);
        if (landType != null && !landType.isBlank()) q.eq(Plot::getLandType, landType);
        if (areaStatus != null && !areaStatus.isBlank()) q.eq(Plot::getAreaStatus, areaStatus);
        q.orderByDesc(Plot::getId);
        return plotMapper.selectPage(new Page<>(pageNum, pageSize), q);
    }

    /**
     * 一张图数据：返回地块列表及 GeoJSON 几何，农户同样按本人过滤。
     */
    public List<Map<String, Object>> mapData() {
        return mapData(null, null, null, null);
    }

    /**
     * 一张图数据，可按视口范围过滤。
     *
     * <p>用地块中心点做范围过滤，前端传入当前地图 bounds 并在外层留出缓冲，
     * 避免一次返回全部地块；四个边界都为空时退化为全量查询。</p>
     */
    public List<Map<String, Object>> mapData(Double minLng, Double minLat, Double maxLng, Double maxLat) {
        LambdaQueryWrapper<Plot> q = new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0);
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole())) q.eq(Plot::getFarmerId, user.getFarmerId());
        if (minLng != null && minLat != null && maxLng != null && maxLat != null) {
            q.between(Plot::getCenterLng, minLng, maxLng)
                    .between(Plot::getCenterLat, minLat, maxLat);
        }
        List<Plot> plots = plotMapper.selectList(q);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Plot p : plots) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("plotCode", p.getPlotCode());
            m.put("ownerName", p.getOwnerName());
            m.put("ownerPhone", p.getOwnerPhone());
            m.put("villageGroup", p.getVillageGroup());
            m.put("landType", p.getLandType());
            m.put("confirmArea", p.getConfirmArea());
            m.put("measuredArea", p.getMeasuredArea());
            m.put("diffArea", p.getDiffArea());
            m.put("diffRate", p.getDiffRate());
            m.put("areaStatus", p.getAreaStatus());
            m.put("overlapFlag", p.getOverlapFlag());
            m.put("overlapInfo", p.getOverlapInfo());
            m.put("farmerId", p.getFarmerId());
            m.put("address", p.getAddress());
            try {
                m.put("geometry", objectMapper.readTree(p.getGeom()));
            } catch (Exception ignored) {
            }
            result.add(m);
        }
        return result;
    }

    /**
     * 地块详情：主表、几何、拐点、附件、核查记录与变更历史。
     */
    public Map<String, Object> detail(Long id) {
        Plot plot = requirePlot(id);
        checkAccess(plot);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("plot", plot);
        m.put("geometry", readGeom(plot.getGeom()));
        m.put("vertices", vertexMapper.selectList(new LambdaQueryWrapper<PlotVertex>().eq(PlotVertex::getPlotId, id).orderByAsc(PlotVertex::getSeq)));
        List<PlotAttachment> attachments = attachmentMapper.selectList(new LambdaQueryWrapper<PlotAttachment>().eq(PlotAttachment::getPlotId, id).orderByDesc(PlotAttachment::getId));
        m.put("attachments", attachments);
        List<VerifyRecord> records = recordMapper.selectList(new LambdaQueryWrapper<VerifyRecord>().eq(VerifyRecord::getPlotId, id).orderByDesc(VerifyRecord::getVerifyDate));
        List<Map<String, Object>> recordVos = new ArrayList<>();
        for (VerifyRecord r : records) {
            Map<String, Object> rm = new HashMap<>();
            rm.put("record", r);
            if (r.getInspectorId() != null) {
                Inspector ins = inspectorMapper.selectById(r.getInspectorId());
                rm.put("inspectorName", ins == null ? "" : ins.getInspectorName());
            }
            recordVos.add(rm);
        }
        m.put("records", recordVos);
        m.put("changes", changeMapper.selectList(new LambdaQueryWrapper<PlotChange>().eq(PlotChange::getPlotId, id).orderByDesc(PlotChange::getId)));
        if (plot.getFarmerId() != null) m.put("farmer", farmerMapper.selectById(plot.getFarmerId()));
        return m;
    }

    /**
     * 保存地块：id 为空新增，否则更新；两种情况都会重算面积并写入变更留痕。
     */
    @Transactional
    public Plot save(PlotSaveReq req) {
        if (req.getId() != null) {
            Plot old = requirePlot(req.getId());
            checkAccess(old);
            return updatePlot(old, req);
        }
        if (req.getPlotCode() == null || req.getPlotCode().isBlank()) req.setPlotCode("GD" + System.currentTimeMillis());
        Plot existing = plotMapper.selectOne(new LambdaQueryWrapper<Plot>()
                .eq(Plot::getPlotCode, req.getPlotCode()).last("limit 1"));
        if (existing != null) {
            if (existing.getIsDeleted() == null || existing.getIsDeleted() == 0) {
                throw new BizException("地块编号已存在");
            }
            // 编号曾被软删除：复活原记录，避免编号永久占用
            existing.setIsDeleted(0);
            return updatePlot(existing, req);
        }
        List<double[]> ring = GeoUtil.parseCoordText(req.getCoords());
        return insertPlot(req, ring, req.getPlotCode());
    }

    private Plot updatePlot(Plot old, PlotSaveReq req) {
        Geometry geometry;
        List<List<double[]>> rings;
        if (req.getCoords() == null || req.getCoords().isBlank()) {
            // 未提交坐标时保留原几何（支持 MultiPolygon 与内环）
            geometry = GeoUtil.parseGeometry(old.getGeom());
            rings = GeoUtil.outerRings(geometry);
        } else {
            List<double[]> ring = GeoUtil.parseCoordText(req.getCoords());
            geometry = GeoUtil.polygonFromRing(ring);
            rings = List.of(ring);
        }
        String code = req.getPlotCode() == null || req.getPlotCode().isBlank() ? old.getPlotCode() : req.getPlotCode();
        if (!code.equals(old.getPlotCode()) && plotMapper.selectCount(new LambdaQueryWrapper<Plot>().eq(Plot::getPlotCode, code)) > 0)
            throw new BizException("地块编号已存在");
        String before = snapshot(old);

        applyBase(old, req, geometry, code, req.getChangeReason(), null);
        plotMapper.updateById(old);
        replaceVertices(old.getId(), rings);
        String after = snapshot(old);
        if (!before.equals(after)) {
            PlotChange change = new PlotChange();
            change.setPlotId(old.getId());
            change.setChangeType(req.getCoords() != null && !req.getCoords().isBlank() ? "GEOM" : "AREA");
            change.setBeforeData(before);
            change.setAfterData(after);
            change.setReason(req.getChangeReason() == null || req.getChangeReason().isBlank() ? "编辑地块信息" : req.getChangeReason());
            change.setOperatorId(AuthContext.userId());
            change.setChangeTime(LocalDateTime.now());
            changeMapper.insert(change);
        }
        logService.record("地块管理", "编辑地块 " + old.getPlotCode(), "PUT", null);
        return old;
    }

    private Plot insertPlot(PlotSaveReq req, List<double[]> ring, String code) {
        Plot plot = new Plot();
        plot.setIsDeleted(0);
        Geometry geometry = GeoUtil.polygonFromRing(ring);
        applyBase(plot, req, geometry, code, req.getChangeReason(), null);
        plotMapper.insert(plot);
        replaceVertices(plot.getId(), List.of(ring));
        logService.record("地块管理", "新增地块 " + code, "POST", null);
        return plot;
    }

    /**
     * 统一的面积核算与基础字段填充。
     *
     * <p>根据外环坐标重算实测面积、中心点与 GeoJSON，计算与确权面积的差值和差异率，
     * 并按系统阈值判定异常状态；新增、编辑、重新核算与导入都复用该方法，保证口径一致。</p>
     */
    private void applyBase(Plot plot, PlotSaveReq req, List<double[]> ring, String code, String reason) {
        applyBase(plot, req, GeoUtil.polygonFromRing(ring), code, reason, null);
    }

    /**
     * 面积核算重载：批量导入时直接传入已查出的农户，避免逐条主键查询。
     */
    private void applyBase(Plot plot, PlotSaveReq req, List<double[]> ring, String code, String reason, Farmer knownFarmer) {
        applyBase(plot, req, GeoUtil.polygonFromRing(ring), code, reason, knownFarmer);
    }

    /**
     * 完整几何面积核算：Polygon/内环/ MultiPolygon 统一走这里。
     */
    private void applyBase(Plot plot, PlotSaveReq req, Geometry geometry, String code, String reason, Farmer knownFarmer) {
        double computed = round4(GeoUtil.areaMu(geometry));
        double[] center = GeoUtil.center(geometry);
        BigDecimal measured = BigDecimal.valueOf(computed);
        BigDecimal confirm = req.getConfirmArea() != null && req.getConfirmArea().compareTo(BigDecimal.ZERO) > 0
                ? req.getConfirmArea().setScale(4, RoundingMode.HALF_UP) : measured;
        BigDecimal diff = measured.subtract(confirm).setScale(4, RoundingMode.HALF_UP);
        BigDecimal rate = confirm.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : diff.multiply(BigDecimal.valueOf(100)).divide(confirm, 2, RoundingMode.HALF_UP);
        boolean abnormal = rate.abs().compareTo(BigDecimal.valueOf(configService.threshold())) > 0;

        plot.setPlotCode(code);
        plot.setVillageGroup(req.getVillageGroup());
        plot.setLandType(req.getLandType() == null || req.getLandType().isBlank() ? "旱地" : req.getLandType());
        plot.setOwnerName(req.getOwnerName());
        plot.setOwnerPhone(req.getOwnerPhone());
        plot.setFarmerId(req.getFarmerId());
        if (req.getFarmerId() != null) {
            Farmer f = farmerMapper.selectById(req.getFarmerId());
            if (f != null) {
                plot.setOwnerName(f.getFarmerName());
                plot.setOwnerPhone(f.getPhone());
                if (req.getVillageGroup() == null || req.getVillageGroup().isBlank()) plot.setVillageGroup(f.getVillageGroup());
                if (plot.getRegionId() == null) plot.setRegionId(f.getRegionId());
            }
        }
        if (plot.getRegionId() == null && plot.getVillageGroup() != null) plot.setRegionId(resolveVillage(plot.getVillageGroup()));
        plot.setConfirmArea(confirm);
        plot.setMeasuredArea(measured);
        plot.setDiffArea(diff);
        plot.setDiffRate(rate);
        plot.setAreaStatus(abnormal ? "ABNORMAL" : "NORMAL");
        plot.setGeom(GeoUtil.toGeoJson(geometry));
        plot.setCenterLng(BigDecimal.valueOf(center[0]).setScale(8, RoundingMode.HALF_UP));
        plot.setCenterLat(BigDecimal.valueOf(center[1]).setScale(8, RoundingMode.HALF_UP));
        plot.setAddress(req.getAddress() == null || req.getAddress().isBlank()
                ? "辽宁省阜新市阜新蒙古族自治县太平镇" + (plot.getVillageGroup() == null ? "" : plot.getVillageGroup())
                : req.getAddress());
        if (req.getRemark() != null) plot.setRemark(req.getRemark());
    }

    private Long resolveVillage(String villageGroup) {
        return villageId(villageGroup, regionMapper.selectList(new LambdaQueryWrapper<Region>().eq(Region::getLevel, 5)));
    }

    /**
     * 用已加载的村列表匹配村组前缀，避免重复查询区划表。
     */
    private Long villageId(String villageGroup, List<Region> villages) {
        return villages.stream().filter(v -> villageGroup.startsWith(v.getRegionName())).map(Region::getId).findFirst().orElse(null);
    }

    private void replaceVertices(Long plotId, List<List<double[]>> rings) {
        vertexMapper.delete(new LambdaQueryWrapper<PlotVertex>().eq(PlotVertex::getPlotId, plotId));
        int seq = 1;
        for (List<double[]> ring : rings) {
            for (double[] p : ring) {
                PlotVertex v = new PlotVertex();
                v.setPlotId(plotId);
                v.setSeq(seq++);
                v.setLng(BigDecimal.valueOf(p[0]));
                v.setLat(BigDecimal.valueOf(p[1]));
                vertexMapper.insert(v);
            }
        }
    }

    private String snapshot(Plot p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("plotCode", p.getPlotCode());
        m.put("villageGroup", p.getVillageGroup());
        m.put("ownerName", p.getOwnerName());
        m.put("ownerPhone", p.getOwnerPhone());
        m.put("landType", p.getLandType());
        m.put("confirmArea", p.getConfirmArea());
        m.put("measuredArea", p.getMeasuredArea());
        m.put("geom", p.getGeom());
        try {
            return objectMapper.writeValueAsString(m);
        } catch (Exception e) {
            return String.valueOf(m);
        }
    }

    /**
     * 从 GeoJSON 批量导入地块。
     *
     * <p>兼容 FeatureCollection 与要素数组，属性字段支持 plot_id/plotCode/code、
     * owner_name/ownerName、village_group/villageGroup、land_type、confirm_area 等别名。
     * 同一地块编号重复导入时执行更新；权属人不存在时自动建立农户档案；
     * 导入完成后自动执行一次重叠检测并记录导入批次统计。</p>
     *
     * @param file 上传的 .geojson/.json 文件
     * @return 批次信息与新增/更新/异常/跳过数量
     */
    @Transactional
    public Map<String, Object> importGeoJson(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("请选择 GeoJSON 文件");
        String name = file.getOriginalFilename() == null ? "land.geojson" : file.getOriginalFilename();
        try {
            return importGeoJson(file.getBytes(), name);
        } catch (IOException e) {
            throw new BizException("读取上传文件失败");
        }
    }

    /**
     * 字节数组入口，供异步导入任务复用（事务仍由 Spring 代理保证）。
     *
     * @param content GeoJSON 文件内容
     * @param name    原始文件名，用于导入批次记录
     */
    @Transactional
    public Map<String, Object> importGeoJson(byte[] content, String name) {
        if (content == null || content.length == 0) throw new BizException("请选择 GeoJSON 文件");
        if (name == null || name.isBlank()) name = "land.geojson";
        JsonNode root;
        try {
            root = objectMapper.readTree(new String(content, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new BizException("GeoJSON 文件解析失败，请检查文件格式");
        }
        JsonNode features = root.isArray() ? root : root.path("features");
        if (!features.isArray() || features.isEmpty()) throw new BizException("文件中未找到地块要素");
        int inserted = 0, updated = 0, abnormal = 0, skipped = 0;
        Set<String> usedCodes = new HashSet<>();
        List<Map<String, Object>> details = new ArrayList<>();

        // 预加载地块编号、农户与村组，避免在要素循环中逐条查询
        Set<String> baseCodes = new HashSet<>();
        Set<String> ownerNames = new HashSet<>();
        for (JsonNode feature : features) {
            JsonNode props = feature.path("properties");
            String base = text(props, "plot_id");
            if (base.isBlank()) base = text(props, "plotCode");
            if (base.isBlank()) base = text(props, "code");
            if (!base.isBlank()) baseCodes.add(base);
            String owner = text(props, "owner_name");
            if (owner.isBlank()) owner = text(props, "ownerName");
            if (!owner.isBlank()) ownerNames.add(owner);
        }
        Map<String, Plot> existingByCode = new HashMap<>();
        if (!baseCodes.isEmpty()) {
            for (Plot p : plotMapper.selectList(new LambdaQueryWrapper<Plot>().in(Plot::getPlotCode, baseCodes))) {
                existingByCode.put(p.getPlotCode(), p);
            }
        }
        Map<String, Farmer> farmerByName = new HashMap<>();
        if (!ownerNames.isEmpty()) {
            for (Farmer f : farmerMapper.selectList(new LambdaQueryWrapper<Farmer>().in(Farmer::getFarmerName, ownerNames))) {
                farmerByName.putIfAbsent(f.getFarmerName(), f);
            }
        }
        List<Region> villages = regionMapper.selectList(new LambdaQueryWrapper<Region>().eq(Region::getLevel, 5));

        for (JsonNode feature : features) {
            JsonNode props = feature.path("properties");
            JsonNode geometry = feature.path("geometry");
            try {
                Geometry geo = GeoUtil.parseGeometry(geometry);
                List<List<double[]>> rings = GeoUtil.outerRings(geo);
                String baseCode = text(props, "plot_id");
                if (baseCode.isBlank()) baseCode = text(props, "plotCode");
                if (baseCode.isBlank()) baseCode = text(props, "code");
                if (baseCode.isBlank()) baseCode = "GD" + (details.size() + 1);
                String code = baseCode;
                int n = 1;
                while (usedCodes.contains(code)) code = baseCode + "-" + (++n);
                usedCodes.add(code);

                String owner = text(props, "owner_name");
                if (owner.isBlank()) owner = text(props, "ownerName");
                String group = text(props, "village_group");
                if (group.isBlank()) group = text(props, "villageGroup");
                String landType = text(props, "land_type");
                if (landType.isBlank()) landType = "旱地";
                BigDecimal confirm = null;
                String areaText = text(props, "confirm_area");
                if (!areaText.isBlank()) {
                    try {
                        confirm = new BigDecimal(areaText);
                    } catch (Exception ignored) {
                    }
                }
                Farmer farmer = null;
                if (!owner.isBlank()) {
                    farmer = farmerByName.get(owner);
                    if (farmer == null) {
                        farmer = new Farmer();
                        farmer.setFarmerName(owner);
                        farmer.setPhone("139" + String.format("%08d", Math.abs((owner + code).hashCode()) % 100000000));
                        farmer.setVillageGroup(group);
                        farmer.setRegionId(group.isBlank() ? null : resolveVillage(group));
                        farmer.setAddress("辽宁省阜新市阜新蒙古族自治县太平镇" + group);
                        farmerMapper.insert(farmer);
                        farmerByName.put(owner, farmer);
                    }
                }

                Plot existing = existingByCode.get(code);
                if (existing == null && !code.equals(baseCode)) {
                    existing = plotMapper.selectOne(new LambdaQueryWrapper<Plot>().eq(Plot::getPlotCode, code).last("limit 1"));
                }
                Plot plot = existing == null ? new Plot() : existing;
                plot.setPlotCode(code);
                plot.setOwnerName(owner.isBlank() ? null : owner);
                plot.setOwnerPhone(farmer == null ? null : farmer.getPhone());
                plot.setFarmerId(farmer == null ? null : farmer.getId());
                plot.setVillageGroup(group);
                plot.setLandType(landType);
                plot.setRegionId(group.isBlank() ? null : villageId(group, villages));
                plot.setConfirmArea(confirm);
                String remark = text(props, "fid").isBlank() ? null : text(props, "fid") + " 号图斑";
                plot.setRemark(remark);
                plot.setIsDeleted(0);
                applyBase(plot, toReq(plot), geo, code, "GeoJSON 批量导入", farmer);
                if (existing == null) {
                    plotMapper.insert(plot);
                    inserted++;
                } else {
                    plotMapper.updateById(plot);
                    updated++;
                }
                replaceVertices(plot.getId(), rings);
                existingByCode.put(code, plot);
                if ("ABNORMAL".equals(plot.getAreaStatus())) abnormal++;
                Map<String, Object> d = new LinkedHashMap<>();
                d.put("code", code);
                d.put("ownerName", plot.getOwnerName());
                d.put("area", plot.getMeasuredArea());
                d.put("status", plot.getAreaStatus());
                details.add(d);
            } catch (Exception e) {
                skipped++;
                Map<String, Object> d = new LinkedHashMap<>();
                d.put("code", text(props, "plot_id"));
                d.put("error", e.getMessage());
                details.add(d);
            }
        }

        AreaCheckBatch batch = new AreaCheckBatch();
        batch.setBatchCode(CodeUtil.next("B"));
        batch.setBatchName(name);
        batch.setPlotCount(inserted + updated);
        batch.setAbnormalCount(abnormal);
        batch.setImporterId(AuthContext.userId());
        batch.setImportTime(LocalDateTime.now());
        List<Map<String, Object>> overlaps = overlapService.detect();
        batch.setRemark("新增 " + inserted + " 个，更新 " + updated + " 个，异常 " + abnormal + " 个，跳过 " + skipped + " 个，重叠冲突 " + overlaps.size() + " 组");
        batchMapper.insert(batch);
        logService.record("面积核查", "批量导入地块 " + name, "POST", batch.getRemark());
        return new LinkedHashMap<>(Map.of(
                "batch", batch,
                "inserted", inserted,
                "updated", updated,
                "abnormal", abnormal,
                "skipped", skipped,
                "total", details.size(),
                "details", details
        ));
    }

    private PlotSaveReq toReq(Plot plot) {
        PlotSaveReq req = new PlotSaveReq();
        req.setOwnerName(plot.getOwnerName());
        req.setOwnerPhone(plot.getOwnerPhone());
        req.setFarmerId(plot.getFarmerId());
        req.setVillageGroup(plot.getVillageGroup());
        req.setLandType(plot.getLandType());
        req.setConfirmArea(plot.getConfirmArea());
        return req;
    }

    private String text(JsonNode props, String key) {
        JsonNode node = props.get(key);
        return node == null || node.isNull() ? "" : node.asText();
    }

    public List<String> villages() {
        return plotMapper.selectList(new LambdaQueryWrapper<Plot>().eq(Plot::getIsDeleted, 0).select(Plot::getVillageGroup))
                .stream().map(Plot::getVillageGroup).filter(Objects::nonNull).distinct().sorted().collect(Collectors.toList());
    }

    /**
     * 按拐点文本计算面积与中心点，供前端表单实时预览。
     *
     * <p>面积的唯一权威仍是后端 GeoUtil，前端不再自行实现公式。</p>
     */
    public Map<String, Object> calcArea(String coords) {
        List<double[]> ring = GeoUtil.parseCoordText(coords);
        double area = round4(GeoUtil.areaMu(ring));
        double[] center = GeoUtil.center(ring);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("area", BigDecimal.valueOf(area));
        m.put("centerLng", BigDecimal.valueOf(center[0]));
        m.put("centerLat", BigDecimal.valueOf(center[1]));
        return m;
    }

    /**
     * 按最新拐点重新核算面积并刷新异常状态。
     */
    @Transactional
    public void recalc(Long id) {
        Plot plot = requirePlot(id);
        Geometry geometry = GeoUtil.parseGeometry(plot.getGeom());
        List<List<double[]>> rings = GeoUtil.outerRings(geometry);
        PlotSaveReq req = toReq(plot);
        applyBase(plot, req, geometry, plot.getPlotCode(), "重新核算面积", null);
        plotMapper.updateById(plot);
        replaceVertices(plot.getId(), rings);
        logService.record("面积核算", "重新核算地块 " + plot.getPlotCode(), "POST", null);
    }

    /**
     * 逻辑删除地块（is_deleted=1），保留历史核查与变更记录。
     */
    public void delete(Long id) {
        Plot plot = requirePlot(id);
        plot.setIsDeleted(1);
        plotMapper.updateById(plot);
        logService.record("地块管理", "删除地块 " + plot.getPlotCode(), "DELETE", null);
    }

    public List<PlotAttachment> attachments(Long plotId) {
        checkAccess(requirePlot(plotId));
        return attachmentMapper.selectList(new LambdaQueryWrapper<PlotAttachment>().eq(PlotAttachment::getPlotId, plotId).orderByDesc(PlotAttachment::getId));
    }

    /**
     * 上传权属或佐证材料：文件落盘后写入 file_info 与 plot_attachment。
     */
    @Transactional
    public PlotAttachment addAttachment(Long plotId, MultipartFile file, String type, String remark) {
        checkAccess(requirePlot(plotId));
        FileInfo info = fileService.upload(file, "PLOT", plotId);
        PlotAttachment a = new PlotAttachment();
        a.setPlotId(plotId);
        a.setFileName(info.getFileName());
        a.setOriginalName(info.getOriginalName());
        a.setFileType(type == null || type.isBlank() ? "权属材料" : type);
        a.setFilePath(info.getFilePath());
        a.setFileSize(info.getFileSize());
        a.setUploaderId(AuthContext.userId());
        a.setUploadTime(LocalDateTime.now());
        a.setRemark(remark);
        attachmentMapper.insert(a);
        logService.record("地块管理", "上传地块佐证材料", "POST", info.getOriginalName());
        return a;
    }

    public void deleteAttachment(Long id) {
        PlotAttachment a = attachmentMapper.selectById(id);
        if (a == null) throw new BizException("附件不存在");
        checkAccess(requirePlot(a.getPlotId()));
        fileService.deleteQuietly(a.getFilePath());
        fileInfoMapper.delete(new LambdaQueryWrapper<FileInfo>().eq(FileInfo::getFilePath, a.getFilePath()));
        attachmentMapper.deleteById(id);
    }

    public Plot requirePlot(Long id) {
        Plot plot = plotMapper.selectById(id);
        if (plot == null || (plot.getIsDeleted() != null && plot.getIsDeleted() == 1)) throw new BizException("地块不存在");
        return plot;
    }

    private void checkAccess(Plot plot) {
        LoginUser user = AuthContext.require();
        if ("FARMER".equals(user.getRole()) && !Objects.equals(plot.getFarmerId(), user.getFarmerId()))
            throw new BizException(403, "无权查看该地块");
    }

    private JsonNode readGeom(String geom) {
        try {
            return objectMapper.readTree(geom);
        } catch (Exception e) {
            return null;
        }
    }

    private double round4(double v) {
        return BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }
}
