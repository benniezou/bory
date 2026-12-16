package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorCheckinQuery;
import com.bory.gad.visitor.dto.VisitorCheckinRequest;
import com.bory.gad.visitor.dto.VisitorCheckinUpdateRequest;
import com.bory.gad.visitor.service.VisitorCheckinService;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * GAD-05.6 入访登记接口。
 *
 * <p>登记、修改、确认入厂、拒绝入厂、标记异常各走各的端点，没有通用改状态入口；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/checkin")
public class VisitorCheckinController extends BaseController {

    private final VisitorCheckinService checkinService;

    public VisitorCheckinController(VisitorCheckinService checkinService) {
        this.checkinService = checkinService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorCheckinQuery query) {
        return getDataTable(checkinService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkinService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_ADD + "')")
    @Log(title = "访客入访登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorCheckinRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(checkinService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_EDIT + "')")
    @Log(title = "访客入访登记修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorCheckinUpdateRequest request) {
        request.setId(id);
        checkinService.update(request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_ENTER + "')")
    @Log(title = "访客确认入厂", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enter")
    public AjaxResult enter(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version) {
        checkinService.enter(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_REJECT + "')")
    @Log(title = "访客拒绝入厂", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        checkinService.reject(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CHECKIN_ABNORMAL + "')")
    @Log(title = "访客标记异常", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/abnormal")
    public AjaxResult abnormal(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestParam("version") Integer version,
                               @RequestParam("reason") String reason) {
        checkinService.abnormal(companyId, id, version, reason);
        return AjaxResult.success();
    }
}
