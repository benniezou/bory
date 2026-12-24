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
import com.bory.crm.quote.dto.CrmQuoteDtos;
import com.bory.crm.quote.service.ICrmQuoteService;
import jakarta.validation.Valid;

/**
 * 销售报价管理。
 */
@RestController
@RequestMapping("/crm/quote")
public class CrmQuoteController extends BaseController
{
    private final ICrmQuoteService quoteService;

    public CrmQuoteController(ICrmQuoteService quoteService)
    {
        this.quoteService = quoteService;
    }

    /**
     * 报价分页列表。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:list')")
    @GetMapping("/list")
    public TableDataInfo list(CrmQuoteDtos.Query query)
    {
        return getDataTable(quoteService.page(startPage(), query));
    }

    /**
     * 报价详情（可选 versionId 指定版本明细）。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id, @RequestParam(required = false) Long versionId)
    {
        return success(quoteService.get(id, versionId));
    }

    /**
     * 新建报价及 V1 草稿版本。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:submit')")
    @RepeatSubmit
    @Log(title = "销售报价", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody CrmQuoteDtos.CreateRequest request)
    {
        return success(quoteService.create(request, getUserId()));
    }

    /**
     * 基于现有报价创建新草稿版本。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:submit')")
    @RepeatSubmit
    @Log(title = "销售报价-新版本", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/version")
    public AjaxResult addVersion(@PathVariable Long id,
            @Valid @RequestBody(required = false) CrmQuoteDtos.VersionCreateRequest request)
    {
        return success(quoteService.createVersion(id, request, getUserId()));
    }

    /**
     * 修改草稿版本（乐观锁）。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:submit')")
    @RepeatSubmit
    @Log(title = "销售报价-修改草稿版本", businessType = BusinessType.UPDATE)
    @PutMapping("/version/{versionId}")
    public AjaxResult editVersion(@PathVariable Long versionId,
            @Valid @RequestBody CrmQuoteDtos.VersionUpdateRequest request)
    {
        return success(quoteService.updateVersion(versionId, request, getUserId()));
    }

    /**
     * 提交报价版本。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:submit')")
    @RepeatSubmit
    @Log(title = "销售报价-提交", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/submit")
    public AjaxResult submit(@PathVariable Long versionId,
            @Valid @RequestBody(required = false) CrmQuoteDtos.SubmitRequest request)
    {
        return success(quoteService.submit(versionId, request, getUserId()));
    }

    /**
     * 客户确认报价版本。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:confirm')")
    @RepeatSubmit
    @Log(title = "销售报价-客户确认", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/confirm")
    public AjaxResult confirm(@PathVariable Long versionId,
            @Valid @RequestBody(required = false) CrmQuoteDtos.ConfirmRequest request)
    {
        return success(quoteService.confirm(versionId, request, getUserId()));
    }

    /**
     * 拒绝报价版本。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:submit')")
    @RepeatSubmit
    @Log(title = "销售报价-拒绝", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/reject")
    public AjaxResult reject(@PathVariable Long versionId,
            @Valid @RequestBody CrmQuoteDtos.RejectRequest request)
    {
        return success(quoteService.reject(versionId, request, getUserId()));
    }

    /**
     * 查询报价版本可转合同金额。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:list')")
    @GetMapping("/version/{versionId}/convertible")
    public AjaxResult convertible(@PathVariable Long versionId)
    {
        return success(quoteService.convertible(versionId));
    }

    /**
     * 查询报价版本来源合同摘要。
     */
    @PreAuthorize("@ss.hasPermi('crm:quote:list')")
    @GetMapping("/version/{versionId}/contracts")
    public AjaxResult contracts(@PathVariable Long versionId)
    {
        return success(quoteService.contracts(versionId));
    }
}
