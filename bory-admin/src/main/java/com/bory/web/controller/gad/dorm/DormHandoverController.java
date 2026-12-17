package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormHandoverPermissions;
import com.bory.gad.dorm.residence.dto.DormHandoverConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverCreateRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverQuery;
import com.bory.gad.dorm.residence.service.IDormHandoverService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 入住交接接口（GAD-06 批次6B）：创建交接单、员工确认（仅允许一次）。
 */
@RestController
@RequestMapping("/gad/dorm/handover")
public class DormHandoverController extends BaseController {

    private final IDormHandoverService handoverService;

    public DormHandoverController(IDormHandoverService handoverService) {
        this.handoverService = handoverService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormHandoverPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormHandoverQuery query) {
        return getDataTable(handoverService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormHandoverPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(handoverService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormHandoverPermissions.ADD + "')")
    @Log(title = "入住交接新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormHandoverCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(handoverService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormHandoverPermissions.CONFIRM + "')")
    @Log(title = "入住交接员工确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) DormHandoverConfirmRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormHandoverConfirmRequest confirmRequest = request == null
                ? new DormHandoverConfirmRequest() : request;
        if (companyId != null && confirmRequest.getCompanyId() == null) {
            confirmRequest.setCompanyId(companyId);
        }
        handoverService.confirm(companyId, id, confirmRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
