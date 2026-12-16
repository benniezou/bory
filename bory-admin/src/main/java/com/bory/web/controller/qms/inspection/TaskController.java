package com.bory.web.controller.qms.inspection;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.inspection.domain.dto.TaskCreateDTO;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.service.IInspectionTaskService;

import jakarta.validation.Valid;

/**
 * 检验任务Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/task")
public class TaskController extends BaseController
{
    @Autowired
    private IInspectionTaskService taskService;

    /**
     * 检验任务分页列表
     */
    @PreAuthorize("@ss.hasPermi('qms:task:list')")
    @GetMapping("/list")
    public TableDataInfo list(InspectionTask query)
    {
        return getDataTable(taskService.selectPage(startPage(), query));
    }

    /**
     * 任务详情（含项目快照与执行单轮次）
     */
    @PreAuthorize("@ss.hasPermi('qms:task:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(taskService.detail(id));
    }

    /**
     * 新建检验任务（按方案匹配并冻结抽样快照）
     */
    @PreAuthorize("@ss.hasPermi('qms:task:add')")
    @Log(title = "检验任务", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody TaskCreateDTO dto)
    {
        return success(taskService.createTask(dto, getUserId()));
    }

    /**
     * 分配检验人
     */
    @PreAuthorize("@ss.hasPermi('qms:task:assign')")
    @Log(title = "检验任务", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable Long id, @RequestParam Long assigneeId)
    {
        taskService.assign(id, assigneeId, getUserId());
        return success();
    }

    /**
     * 取消任务
     */
    @PreAuthorize("@ss.hasPermi('qms:task:cancel')")
    @Log(title = "检验任务", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        taskService.cancel(id, reason, getUserId());
        return success();
    }
}
