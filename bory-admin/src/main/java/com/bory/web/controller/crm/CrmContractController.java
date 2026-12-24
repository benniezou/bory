package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.crm.contract.dto.CrmContractDtos;
import com.bory.crm.contract.service.ICrmContractService;
import jakarta.validation.Valid;

/**
 * CRM-04 销售合同管理。
 */
@RestController
@RequestMapping("/crm/contract")
public class CrmContractController extends BaseController
{
    private final ICrmContractService contractService;

    public CrmContractController(ICrmContractService contractService)
    {
        this.contractService = contractService;
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @GetMapping("/list")
    public TableDataInfo list(CrmContractDtos.Query query)
    {
        return getDataTable(contractService.page(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @GetMapping("/line-options")
    public AjaxResult lineOptions(@RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long materialId)
    {
        return success(contractService.lineOptions(customerId, materialId));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(contractService.get(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @GetMapping("/{id}/changes")
    public AjaxResult listChanges(@PathVariable Long id)
    {
        return success(contractService.listChanges(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @GetMapping("/quote-version/{versionId}/availability")
    public AjaxResult quoteVersionAvailability(@PathVariable Long versionId)
    {
        return success(contractService.getQuoteVersionAvailability(versionId));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @RepeatSubmit
    @Log(title = "销售合同", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CrmContractDtos.CreateRequest request)
    {
        return success(contractService.create(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @RepeatSubmit
    @Log(title = "销售合同-报价转合同", businessType = BusinessType.INSERT)
    @PostMapping("/from-quote-version")
    public AjaxResult addFromQuoteVersion(@Valid @RequestBody CrmContractDtos.FromQuoteVersionRequest request)
    {
        return success(contractService.createFromQuoteVersion(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @RepeatSubmit
    @Log(title = "销售合同", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody CrmContractDtos.UpdateRequest request)
    {
        return success(contractService.update(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:list')")
    @RepeatSubmit
    @Log(title = "销售合同-提交审批", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmContractDtos.SubmitRequest request)
    {
        return success(contractService.submit(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:approve')")
    @RepeatSubmit
    @Log(title = "销售合同-审批", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmContractDtos.ApproveRequest request)
    {
        return success(contractService.approve(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:approve')")
    @RepeatSubmit
    @Log(title = "销售合同-驳回", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable Long id, @Valid @RequestBody CrmContractDtos.RejectRequest request)
    {
        return success(contractService.reject(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:approve')")
    @RepeatSubmit
    @Log(title = "销售合同-生效", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/activate")
    public AjaxResult activate(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmContractDtos.ActivateRequest request)
    {
        return success(contractService.activate(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:change')")
    @RepeatSubmit
    @Log(title = "销售合同-发起变更", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/change")
    public AjaxResult createChange(@PathVariable Long id,
            @Valid @RequestBody CrmContractDtos.ChangeCreateRequest request)
    {
        return success(contractService.createChange(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:change')")
    @RepeatSubmit
    @Log(title = "销售合同-提交变更审批", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/submit")
    public AjaxResult submitChange(@PathVariable Long changeId,
            @RequestBody(required = false) @Valid CrmContractDtos.SubmitRequest request)
    {
        return success(contractService.submitChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:approve')")
    @RepeatSubmit
    @Log(title = "销售合同-变更审批", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/approve")
    public AjaxResult approveChange(@PathVariable Long changeId,
            @RequestBody(required = false) @Valid CrmContractDtos.ApproveRequest request)
    {
        return success(contractService.approveChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:approve')")
    @RepeatSubmit
    @Log(title = "销售合同-变更驳回", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/reject")
    public AjaxResult rejectChange(@PathVariable Long changeId,
            @Valid @RequestBody CrmContractDtos.RejectRequest request)
    {
        return success(contractService.rejectChange(changeId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:contract:change')")
    @RepeatSubmit
    @Log(title = "销售合同-应用变更", businessType = BusinessType.UPDATE)
    @PostMapping("/change/{changeId}/apply")
    public AjaxResult applyChange(@PathVariable Long changeId,
            @RequestBody(required = false) @Valid CrmContractDtos.ChangeApplyRequest request)
    {
        return success(contractService.applyChange(changeId, request, getUserId()));
    }
}
