package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.ReceptionQuery;
import com.bory.gad.visitor.dto.ReceptionRequest;
import com.bory.gad.visitor.service.VisitorReceptionService;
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
 * GAD-05.8 访客接待安排接口。
 *
 * <p>创建/修改维护接待计划与接待人员；开始、完成、取消各走各的端点，没有通用改状态入口；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/reception")
public class VisitorReceptionController extends BaseController {

    private final VisitorReceptionService receptionService;

    public VisitorReceptionController(VisitorReceptionService receptionService) {
        this.receptionService = receptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReceptionQuery query) {
        return getDataTable(receptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(receptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_ADD + "')")
    @Log(title = "访客接待安排新建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReceptionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(receptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_EDIT + "')")
    @Log(title = "访客接待安排修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReceptionRequest request) {
        request.setId(id);
        receptionService.update(request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_START + "')")
    @Log(title = "访客接待开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version) {
        receptionService.start(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_COMPLETE + "')")
    @Log(title = "访客接待完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestParam("version") Integer version,
                               @RequestParam("result") String result) {
        receptionService.complete(companyId, id, version, result);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.RECEPTION_CANCEL + "')")
    @Log(title = "访客接待取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        receptionService.cancel(companyId, id, version, reason);
        return AjaxResult.success();
    }
}
