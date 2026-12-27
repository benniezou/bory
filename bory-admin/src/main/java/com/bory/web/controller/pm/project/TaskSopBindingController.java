package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.dto.TaskSopBindDTO;
import com.bory.pm.domain.dto.TaskSopFreezeDTO;
import com.bory.pm.domain.dto.TaskSopSupersedeDTO;
import com.bory.pm.service.ITaskSopBindingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 任务-SOP 版本绑定Controller（pm-spec §8.3）
 * <p>
 * 权限码 pm:task:sop:query / pm:task:sop:bind 为实现细化项（文档未逐条定义，已登记）。
 * 换版一律 SUPERSEDED 留痕，禁静默改 ACTIVE 行 sop_version_id；基线冻结写 frozen_at/frozen_by。
 *
 * @author bory
 * @date 2026-12-27
 */
@RestController
@RequestMapping("/pm/task/{taskId}/sop-bindings")
public class TaskSopBindingController extends BaseController
{
    private final ITaskSopBindingService taskSopBindingService;

    public TaskSopBindingController(ITaskSopBindingService taskSopBindingService)
    {
        this.taskSopBindingService = taskSopBindingService;
    }

    /** 绑定列表；includeHistory=true 时含 RELEASED/SUPERSEDED 留痕行 */
    @PreAuthorize("@ss.hasPermi('pm:task:sop:query')")
    @GetMapping
    public AjaxResult list(@PathVariable Long taskId,
            @RequestParam(required = false, defaultValue = "false") Boolean includeHistory)
    {
        return success(Boolean.TRUE.equals(includeHistory)
                ? taskSopBindingService.listBindings(taskId)
                : taskSopBindingService.listActiveBindings(taskId));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:sop:bind')")
    @Log(title = "任务SOP绑定", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult bind(@PathVariable Long taskId, @Valid @RequestBody TaskSopBindDTO dto)
    {
        Long bindingId = taskSopBindingService.bind(taskId, dto);
        return AjaxResult.success("绑定成功", String.valueOf(bindingId));
    }

    /** 释放：ACTIVE→RELEASED 留痕，不物理删除 */
    @PreAuthorize("@ss.hasPermi('pm:task:sop:bind')")
    @Log(title = "任务SOP绑定释放", businessType = BusinessType.DELETE)
    @DeleteMapping("/{bindingId}")
    public AjaxResult release(@PathVariable Long bindingId,
            @RequestParam(required = false) String reason)
    {
        return toAjax(taskSopBindingService.release(bindingId, reason));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:sop:bind')")
    @Log(title = "任务SOP绑定换版", businessType = BusinessType.UPDATE)
    @PostMapping("/{bindingId}/supersede")
    public AjaxResult supersede(@PathVariable Long bindingId, @Valid @RequestBody TaskSopSupersedeDTO dto)
    {
        Long newBindingId = taskSopBindingService.supersede(bindingId, dto);
        return AjaxResult.success("换版成功", String.valueOf(newBindingId));
    }

    /** 基线冻结（阶段门评审通过回调/授权动作）：写 sop_version_id + frozen_at/frozen_by */
    @PreAuthorize("@ss.hasPermi('pm:task:sop:bind')")
    @Log(title = "任务SOP基线冻结", businessType = BusinessType.UPDATE)
    @PostMapping("/freeze")
    public AjaxResult freeze(@PathVariable Long taskId, @RequestBody(required = false) TaskSopFreezeDTO dto)
    {
        int count = taskSopBindingService.freezeBaseline(taskId,
                dto == null ? new TaskSopFreezeDTO() : dto);
        return AjaxResult.success("冻结完成", count);
    }
}
