package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.dto.DeliverableHandoverDTO;
import com.bory.pm.domain.dto.DeliverableVersionReviewDTO;
import com.bory.pm.domain.dto.DeliverableVersionSaveDTO;
import com.bory.pm.domain.dto.DeliverableWaiveDTO;
import com.bory.pm.service.IDeliverableVersionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交付物版本Controller（pm-spec §8.2，六态状态机 + NATIVE/REFERENCE 二分 + 豁免/移交）
 *
 * @author bory
 * @date 2026-12-27
 */
@RestController
@RequestMapping("/pm/deliverable")
public class DeliverableVersionController extends BaseController
{
    private final IDeliverableVersionService deliverableVersionService;

    public DeliverableVersionController(IDeliverableVersionService deliverableVersionService)
    {
        this.deliverableVersionService = deliverableVersionService;
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:query')")
    @GetMapping("/{id}/versions")
    public AjaxResult listVersions(@PathVariable Long id)
    {
        return success(deliverableVersionService.listVersions(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:add')")
    @Log(title = "交付物版本", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/version")
    public AjaxResult addVersion(@PathVariable Long id, @Valid @RequestBody DeliverableVersionSaveDTO dto)
    {
        Long versionId = deliverableVersionService.createVersion(id, dto);
        return AjaxResult.success("新增成功", String.valueOf(versionId));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:submit')")
    @Log(title = "交付物版本提交", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/submit")
    public AjaxResult submit(@PathVariable Long versionId)
    {
        return toAjax(deliverableVersionService.submit(versionId));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:accept')")
    @Log(title = "交付物版本评审", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/review")
    public AjaxResult review(@PathVariable Long versionId, @Valid @RequestBody DeliverableVersionReviewDTO dto)
    {
        return toAjax(deliverableVersionService.review(versionId, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:edit')")
    @Log(title = "交付物版本撤回", businessType = BusinessType.UPDATE)
    @PostMapping("/version/{versionId}/withdraw")
    public AjaxResult withdraw(@PathVariable Long versionId)
    {
        return toAjax(deliverableVersionService.withdraw(versionId));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:waive')")
    @Log(title = "交付物豁免", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/waive")
    public AjaxResult waive(@PathVariable Long id, @Valid @RequestBody DeliverableWaiveDTO dto)
    {
        return toAjax(deliverableVersionService.waive(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:handover')")
    @Log(title = "交付物移交", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/handover")
    public AjaxResult handover(@PathVariable Long id, @RequestBody(required = false) DeliverableHandoverDTO dto)
    {
        return toAjax(deliverableVersionService.handover(id, dto == null ? new DeliverableHandoverDTO() : dto));
    }
}
