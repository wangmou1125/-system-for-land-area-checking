package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.dto.ImportTaskState;
import com.land.landcheck.dto.PlotSaveReq;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.PlotAttachment;
import com.land.landcheck.service.ImportTaskService;
import com.land.landcheck.service.OverlapService;
import com.land.landcheck.service.PlotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 地块接口。
 *
 * <p>提供地块分页、一张图数据、详情、增删改、GeoJSON 导入、面积重算、
 * 附件与重叠检测。查询接口对所有登录用户开放（农户由服务层按本人过滤），
 * 写操作仅管理员与核查员可用，删除仅管理员可用。</p>
 */
@RestController
@RequestMapping("/api/plots")
@RequiredArgsConstructor
public class PlotController {

    private final PlotService plotService;
    private final OverlapService overlapService;
    private final ImportTaskService importTaskService;

    /**
     * 分页查询地块。
     *
     * @param pageNum    页码，从 1 开始
     * @param pageSize   每页条数，最大 500
     * @param keyword    地块编号/权属人/电话模糊匹配
     * @param village    村组筛选
     * @param landType   地类筛选
     * @param areaStatus 面积状态筛选
     */
    @GetMapping
    public Result<Page<Plot>> page(@RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(defaultValue = "10") int pageSize,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) String village,
                                   @RequestParam(required = false) String landType,
                                   @RequestParam(required = false) String areaStatus) {
        return Result.ok(plotService.page(pageNum, pageSize, keyword, village, landType, areaStatus));
    }

    /**
     * 一张图数据：返回地块属性与 GeoJSON 几何。
     */
    @GetMapping("/map")
    public Result<List<Map<String, Object>>> map(@RequestParam(required = false) Double minLng,
                                                 @RequestParam(required = false) Double minLat,
                                                 @RequestParam(required = false) Double maxLng,
                                                 @RequestParam(required = false) Double maxLat) {
        return Result.ok(plotService.mapData(minLng, minLat, maxLng, maxLat));
    }

    /**
     * 查询全部村组名称，供地图与列表筛选。
     */
    @GetMapping("/villages")
    public Result<List<String>> villages() {
        return Result.ok(plotService.villages());
    }

    /**
     * 查询当前已标记的重叠冲突地块（只读）。
     *
     * <p>检测与回写统一走 POST /detect-overlaps，GET 不再产生写操作。</p>
     */
    @GetMapping("/overlaps")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Map<String, Object>>> overlaps() {
        return Result.ok(overlapService.listMarked());
    }

    /**
     * 手动执行重叠检测并刷新地块标记。
     */
    @PostMapping("/detect-overlaps")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Map<String, Object>>> detectOverlaps() {
        return Result.ok(overlapService.detect());
    }

    /**
     * 地块详情：包含几何、拐点、附件、核查记录与变更历史。
     */
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(plotService.detail(id));
    }

    /**
     * 新增地块，保存时自动核算面积。
     */
    @PostMapping
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Plot> save(@Valid @RequestBody PlotSaveReq req) {
        return Result.ok(plotService.save(req));
    }

    /**
     * 更新地块。
     */
    @PutMapping("/{id}")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Plot> update(@PathVariable Long id, @Valid @RequestBody PlotSaveReq req) {
        req.setId(id);
        return Result.ok(plotService.save(req));
    }

    /**
     * 逻辑删除地块，仅管理员可操作。
     */
    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        plotService.delete(id);
        return Result.ok();
    }

    /**
     * 上传 GeoJSON 批量导入地块，并自动核算面积、检测重叠。
     */
    @PostMapping("/import")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Map<String, Object>> importGeoJson(@RequestParam("file") MultipartFile file) {
        return Result.ok(plotService.importGeoJson(file));
    }

    /**
     * 提交异步导入任务：立即返回 taskId，前端轮询进度。
     */
    @PostMapping("/import/async")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<ImportTaskState> importAsync(@RequestParam("file") MultipartFile file) {
        return Result.ok(importTaskService.submit(file, AuthContext.require()));
    }

    /**
     * 查询异步导入任务状态。
     */
    @GetMapping("/import/tasks/{taskId}")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<ImportTaskState> importTask(@PathVariable String taskId) {
        return Result.ok(importTaskService.get(taskId, AuthContext.require()));
    }

    /**
     * 按拐点文本预览面积，前端表单使用。
     */
    @PostMapping("/calc-area")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Map<String, Object>> calcArea(@Valid @RequestBody PlotSaveReq req) {
        return Result.ok(plotService.calcArea(req.getCoords()));
    }

    /**
     * 按当前拐点重新核算地块面积。
     */
    @PostMapping("/{id}/recalc")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Void> recalc(@PathVariable Long id) {
        plotService.recalc(id);
        return Result.ok();
    }

    /**
     * 查询地块的权属与佐证材料。
     */
    @GetMapping("/{id}/attachments")
    public Result<List<PlotAttachment>> attachments(@PathVariable Long id) {
        return Result.ok(plotService.attachments(id));
    }

    /**
     * 上传地块附件。
     *
     * @param type   材料类型，默认“权属材料”
     * @param remark 备注
     */
    @PostMapping("/{id}/attachments")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<PlotAttachment> uploadAttachment(@PathVariable Long id,
                                                   @RequestParam("file") MultipartFile file,
                                                   @RequestParam(required = false) String type,
                                                   @RequestParam(required = false) String remark) {
        return Result.ok(plotService.addAttachment(id, file, type, remark));
    }

    /**
     * 删除地块附件。
     */
    @DeleteMapping("/attachments/{id}")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Void> deleteAttachment(@PathVariable Long id) {
        plotService.deleteAttachment(id);
        return Result.ok();
    }
}
