package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.dto.TaskDeliverableLinkDTO;
import com.bory.pm.service.ITaskDeliverableService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 任务-交付物关系Controller（A03 §8 四关系 + 一期两列唯一）
 * <p>
 * 任务详情「任务关系」读 /pm/task/{taskId}/deliverables；
 * 交付物详情六页签「任务关系」读 /pm/deliverable/{deliverableId}/task-links。
 * 关系建立/解除沿用任务编辑与交付物编辑权限，由服务层校验项目可编辑。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/pm")
public class TaskDeliverableController extends BaseController
{
    private final ITaskDeliverableService taskDeliverableService;

    public TaskDeliverableController(ITaskDeliverableService taskDeliverableService)
    {
        this.taskDeliverableService = taskDeliverableService;
    }

    /** 任务关联的交付物关系列表 */
    @PreAuthorize("@ss.hasAnyPermi('pm:task:query,pm:deliverable:query')")
    @GetMapping("/task/{taskId}/deliverables")
    public AjaxResult listByTask(@PathVariable Long taskId)
    {
        return success(taskDeliverableService.listByTask(taskId));
    }

    /** 交付物关联的任务关系列表 */
    @PreAuthorize("@ss.hasPermi('pm:deliverable:query')")
    @GetMapping("/deliverable/{deliverableId}/task-links")
    public AjaxResult listByDeliverable(@PathVariable Long deliverableId)
    {
        return success(taskDeliverableService.listByDeliverable(deliverableId));
    }

    /** 建立任务-交付物关系（PRODUCES/CONTRIBUTES/USES/VERIFIES） */
    @PreAuthorize("@ss.hasAnyPermi('pm:task:edit,pm:deliverable:edit')")
    @Log(title = "任务交付物关系", businessType = BusinessType.INSERT)
    @PostMapping("/task/{taskId}/deliverables")
    public AjaxResult link(@PathVariable Long taskId, @Valid @RequestBody TaskDeliverableLinkDTO dto)
    {
        Long linkId = taskDeliverableService.link(taskId, dto);
        return AjaxResult.success("关联成功", String.valueOf(linkId));
    }

    /** 解除任务-交付物关系（逻辑删除，校验关系归属任务） */
    @PreAuthorize("@ss.hasAnyPermi('pm:task:edit,pm:deliverable:edit')")
    @Log(title = "任务交付物关系", businessType = BusinessType.DELETE)
    @DeleteMapping("/task/{taskId}/deliverables/{linkId}")
    public AjaxResult unlink(@PathVariable Long taskId, @PathVariable Long linkId)
    {
        return toAjax(taskDeliverableService.unlink(taskId, linkId));
    }
}
