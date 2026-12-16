package com.bory.web.controller.gad.base;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.base.contract.constants.ContractPermissions;
import com.bory.gad.base.contract.dto.ContractActionRequest;
import com.bory.gad.base.contract.dto.ContractQuery;
import com.bory.gad.base.contract.dto.ContractUpsertRequest;
import com.bory.gad.base.contract.service.IContractService;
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
 * 行政合同档案接口（GAD-01.04）。
 *
 * <p>状态机：DRAFT → PENDING → ACTIVE/REJECTED；ACTIVE → TERMINATED/EXPIRED；ACTIVE/EXPIRED/TERMINATED → CLOSED；
 * 审核/驳回与终止要求非制单人/提交人本人操作。
 */
@RestController
@RequestMapping("/gad/base/contract")
public class GadContractController extends BaseController {

    private final IContractService contractService;

    public GadContractController(IContractService contractService) {
        this.contractService = contractService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ContractQuery query) {
        return getDataTable(contractService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(contractService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.QUERY + "')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(contractService.versions(companyId, id));
    }

    /** 到期提醒只读列表：ACTIVE 且 end_date 落在 [今天, 今天+days] 内。 */
    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.EXPIRE + "')")
    @GetMapping("/expiring")
    public AjaxResult expiring(@RequestParam("companyId") Long companyId,
                               @RequestParam(value = "days", required = false, defaultValue = "30") Integer days) {
        return AjaxResult.success(contractService.expiring(companyId, days));
    }

    // ------------------------------------------------------------ 单据维护

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.ADD + "')")
    @Log(title = "行政合同新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ContractUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(contractService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.EDIT + "')")
    @Log(title = "行政合同修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ContractUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        contractService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 状态动作

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.SUBMIT + "')")
    @Log(title = "行政合同提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contractService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.REVIEW + "')")
    @Log(title = "行政合同审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) ContractActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contractService.approve(companyId, id, commentOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.REVIEW + "')")
    @Log(title = "行政合同驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ContractActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contractService.reject(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.TERMINATE + "')")
    @Log(title = "行政合同终止", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/terminate")
    public AjaxResult terminate(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId,
                                @RequestBody(required = false) ContractActionRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contractService.terminate(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ContractPermissions.CLOSE + "')")
    @Log(title = "行政合同关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) ContractActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        contractService.close(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    private static String reasonOf(ContractActionRequest request) {
        if (request == null) {
            return null;
        }
        return request.getReason() != null ? request.getReason() : request.getComment();
    }

    private static String commentOf(ContractActionRequest request) {
        if (request == null) {
            return null;
        }
        return request.getComment() != null ? request.getComment() : request.getReason();
    }
}
