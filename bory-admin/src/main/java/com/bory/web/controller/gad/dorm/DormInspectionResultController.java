package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.inspection.constants.DormInspectionResultPermissions;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultQuery;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultReplaceRequest;
import com.bory.gad.dorm.inspection.dto.DormInspectionResultRequest;
import com.bory.gad.dorm.inspection.service.IDormInspectionResultService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 宿舍检查结果明细接口（GAD-06 批次6C）：列表（必传检查记录ID）、详情、新增、修改、删除、整单替换。
 */
@RestController
@RequestMapping("/gad/dorm/inspection-result")
public class DormInspectionResultController extends BaseController {

    private final IDormInspectionResultService resultService;

    public DormInspectionResultController(IDormInspectionResultService resultService) {
        this.resultService = resultService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormInspectionResultQuery query) {
        return getDataTable(resultService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(resultService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.ADD + "')")
    @Log(title = "宿舍检查结果明细新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody DormInspectionResultRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(resultService.add(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.EDIT + "')")
    @Log(title = "宿舍检查结果明细修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormInspectionResultRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        resultService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.DELETE + "')")
    @Log(title = "宿舍检查结果明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        resultService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormInspectionResultPermissions.EDIT + "')")
    @Log(title = "宿舍检查结果明细整单替换", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody DormInspectionResultReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(resultService.replace(request, idempotencyKey));
    }
}
