package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.dto.DeliverableDeliverDTO;
import com.bory.pm.domain.dto.DeliverableReviewDTO;
import com.bory.pm.domain.dto.DeliverableSaveDTO;
import com.bory.pm.service.IDeliverableService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目交付物Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/deliverable")
public class DeliverableController extends BaseController
{
    private final IDeliverableService deliverableService;

    public DeliverableController(IDeliverableService deliverableService)
    {
        this.deliverableService = deliverableService;
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProjectDeliverable query)
    {
        return getDataTable(deliverableService.pageDeliverables(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(deliverableService.getDeliverable(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:add')")
    @Log(title = "项目交付物", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody DeliverableSaveDTO dto)
    {
        Long id = deliverableService.createDeliverable(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:edit')")
    @Log(title = "项目交付物", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody DeliverableSaveDTO dto)
    {
        return toAjax(deliverableService.updateDeliverable(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:remove')")
    @Log(title = "项目交付物", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(deliverableService.deleteDeliverables(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:review')")
    @Log(title = "交付物审核", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id, @Valid @RequestBody DeliverableReviewDTO dto)
    {
        return toAjax(deliverableService.review(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:deliverable:deliver')")
    @Log(title = "交付物交付", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/deliver")
    public AjaxResult deliver(@PathVariable Long id, @Valid @RequestBody DeliverableDeliverDTO dto)
    {
        return toAjax(deliverableService.deliver(id, dto));
    }
}
