package com.bory.web.controller.production.order;

import java.time.LocalDateTime;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.domain.ProdInspTask;
import com.bory.mes.production.domain.dto.ProdInspPlanSaveDTO;
import com.bory.mes.production.domain.dto.ProdInspTaskSubmitDTO;
import com.bory.mes.production.service.IProdInspPlanService;
import com.bory.mes.production.service.IProdInspTaskService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产巡检Controller（巡检计划 + 巡检任务）
 * <p>
 * 计划定义「对什么对象、按什么时间规则、用哪套检验标准」周期巡检，启用后由
 * Quartz（prodInspScheduleTask）每分钟滚动生成任务；任务中心负责现场执行，
 * 提交时服务端重算单项判定，不合格联动生成 IPQC 来源的 NCR。
 * 排程相关动作（启用/停用/预览/立即排程）只改任务生成，不影响已生成任务的执行。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/production/inspection")
public class ProductionInspectionController extends BaseController
{
    @Autowired
    private IProdInspPlanService planService;

    @Autowired
    private IProdInspTaskService taskService;

    // ==================== 巡检计划 ====================

    /**
     * 巡检计划分页列表
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:list')")
    @GetMapping("/plan/list")
    public TableDataInfo planList(ProdInspPlan query)
    {
        return getDataTable(planService.selectPlanPage(startPage(), query));
    }

    /**
     * 巡检计划详情
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:query')")
    @GetMapping("/plan/{id}")
    public AjaxResult planInfo(@PathVariable Long id)
    {
        return success(planService.selectPlanById(id));
    }

    /**
     * 新建/修改巡检计划：编码中心发号，启用时立即生成未来 24h 任务
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:add')")
    @Log(title = "巡检计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan")
    public AjaxResult planSave(@Valid @RequestBody ProdInspPlanSaveDTO dto)
    {
        return success(planService.savePlan(dto, getUsername()));
    }

    /**
     * 修改巡检计划
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:edit')")
    @Log(title = "巡检计划", businessType = BusinessType.UPDATE)
    @PutMapping("/plan")
    public AjaxResult planEdit(@Valid @RequestBody ProdInspPlanSaveDTO dto)
    {
        return success(planService.savePlan(dto, getUsername()));
    }

    /**
     * 批量删除巡检计划（启用中的计划需先停用）
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:remove')")
    @Log(title = "巡检计划", businessType = BusinessType.DELETE)
    @DeleteMapping("/plan/{ids}")
    public AjaxResult planRemove(@PathVariable Long[] ids)
    {
        planService.removePlanByIds(ids, getUsername());
        return success();
    }

    /**
     * 启用/停用巡检计划（status=ENABLED/DISABLED）
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:enable')")
    @Log(title = "巡检计划启停", businessType = BusinessType.UPDATE)
    @PutMapping("/plan/status/{id}")
    public AjaxResult planChangeStatus(@PathVariable Long id, @RequestParam String status)
    {
        planService.changePlanStatus(id, status, getUsername());
        return success();
    }

    /**
     * 计划变更历史（版本倒序）
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:query')")
    @GetMapping("/plan/history/{id}")
    public AjaxResult planHistory(@PathVariable Long id)
    {
        return success(planService.selectPlanHistory(id));
    }

    /**
     * 排程预览：未来 N 小时（默认 24，上限 168）的执行时间点
     */
    @PreAuthorize("@ss.hasPermi('production:inspPlan:query')")
    @GetMapping("/plan/preview/{id}")
    public AjaxResult planPreview(@PathVariable Long id, @RequestParam(required = false) Integer hours)
    {
        return success(planService.previewScheduleTimes(id, hours));
    }

    // ==================== 巡检任务 ====================

    /**
     * 巡检任务分页列表（可按计划执行时间区间过滤）
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:list')")
    @GetMapping("/task/list")
    public TableDataInfo taskList(ProdInspTask query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedTo)
    {
        return getDataTable(taskService.selectTaskPage(startPage(), query, plannedFrom, plannedTo));
    }

    /**
     * 巡检任务详情（主档 + 检验标准名称 + 实测明细）
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:query')")
    @GetMapping("/task/{id}")
    public AjaxResult taskInfo(@PathVariable Long id)
    {
        return success(taskService.selectTaskDetail(id));
    }

    /**
     * 暂存现场实测值（任务转执行中）
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:execute')")
    @Log(title = "巡检任务执行", businessType = BusinessType.UPDATE)
    @PostMapping("/task/draft/{id}")
    public AjaxResult taskDraft(@PathVariable Long id, @Valid @RequestBody ProdInspTaskSubmitDTO dto)
    {
        taskService.saveTaskDraft(id, dto, getUsername());
        return success();
    }

    /**
     * 提交巡检任务：服务端重算单项判定，不合格联动生成 NCR
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:execute')")
    @Log(title = "巡检任务提交", businessType = BusinessType.UPDATE)
    @PostMapping("/task/submit/{id}")
    public AjaxResult taskSubmit(@PathVariable Long id, @Valid @RequestBody ProdInspTaskSubmitDTO dto)
    {
        taskService.submitTask(id, dto, getUsername());
        return success();
    }

    /**
     * 取消巡检任务
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:cancel')")
    @Log(title = "巡检任务取消", businessType = BusinessType.UPDATE)
    @PutMapping("/task/cancel/{id}")
    public AjaxResult taskCancel(@PathVariable Long id)
    {
        taskService.cancelTask(id, getUsername());
        return success();
    }

    /**
     * 任务中心顶部统计
     */
    @PreAuthorize("@ss.hasPermi('production:inspTask:list')")
    @GetMapping("/task/stats")
    public AjaxResult taskStats()
    {
        return success(taskService.selectTaskStats());
    }
}
