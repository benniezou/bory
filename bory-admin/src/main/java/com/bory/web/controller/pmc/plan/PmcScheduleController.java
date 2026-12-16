package com.bory.web.controller.pmc.plan;

import jakarta.validation.Valid;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.PmcSchedulePlan;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.domain.vo.PmcScheduleExecVO;
import com.bory.pmc.service.IPmcScheduleExecService;
import com.bory.pmc.service.IPmcScheduleService;
import org.springframework.beans.factory.annotation.Autowired;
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
 * PMC 生产排程 Controller（/pmc/schedule）
 * <p>
 * 流程：建计划（挂 MPS 来源或独立排程）→ 自动排程铺任务（幂等，可反复重排）→
 * 负荷视图核对产能冲突 → 手工微调 → 发布（DRAFT→PUBLISHED，日期对外承诺）→
 * 建 DRAFT 生产工单（绝不自动下达，锁料时机由计划员在工单侧决定）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/schedule")
public class PmcScheduleController extends BaseController
{
    @Autowired
    private IPmcScheduleService scheduleService;

    @Autowired
    private IPmcScheduleExecService scheduleExecService;

    /**
     * 计划分页列表（计划号/名称模糊，状态/来源MPS精确），带任务计数
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmcSchedulePlan query)
    {
        return getDataTable(scheduleService.selectPlanPage(startPage(), query));
    }

    /**
     * 计划详情（含任务明细）
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(scheduleService.selectPlanById(id));
    }

    /**
     * 新建排程计划：计划号由编码中心 PMC_SCHEDULE_PLAN 发号，状态固定 DRAFT
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:add')")
    @Log(title = "PMC排程计划", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody PmcSchedulePlan plan)
    {
        return success(scheduleService.createPlan(plan, getUsername()));
    }

    /**
     * 修改计划（仅 DRAFT）：名称/展望期/备注；有任务后禁改来源 MPS 计划
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:edit')")
    @Log(title = "PMC排程计划", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PmcSchedulePlan plan)
    {
        scheduleService.updatePlan(plan, getUsername());
        return success();
    }

    /**
     * 删除计划（连带任务）：已发布或有已建单任务拒绝
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:remove')")
    @Log(title = "PMC排程计划", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        scheduleService.deletePlans(ids, getUsername());
        return success();
    }

    /**
     * 自动排程：把来源 MPS 已审核行（或独立排程手工行）按车间日历铺成任务。
     * 幂等重排；已建单任务存在时拒绝；未排程行在结果 rejectedLines 中返回。
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:add')")
    @Log(title = "PMC自动排程", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/auto")
    public AjaxResult auto(@PathVariable Long id, @RequestBody(required = false) IPmcScheduleService.AutoScheduleRequest request)
    {
        return success(scheduleService.autoSchedule(id, request, getUsername()));
    }

    /**
     * 产能负荷矩阵：计划展望期内 车间×日期 的任务占用 vs 日历产能（OVER/FULL/FREE）
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:list')")
    @GetMapping("/{id}/load")
    public AjaxResult load(@PathVariable Long id)
    {
        return success(scheduleService.selectPlanLoad(id));
    }

    /**
     * 手工调整任务：仅 PENDING 可改，改车间/开工日/数量时按日历重算工期与同日序号
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:edit')")
    @Log(title = "PMC排程任务调整", businessType = BusinessType.UPDATE)
    @PutMapping("/task")
    public AjaxResult editTask(@Valid @RequestBody PmcScheduleTask task)
    {
        scheduleService.updateTask(task, getUsername());
        return success();
    }

    /**
     * 删除任务：已建生产工单的任务拒绝
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:remove')")
    @Log(title = "PMC排程任务删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/task/{ids}")
    public AjaxResult removeTasks(@PathVariable Long[] ids)
    {
        return success(scheduleService.deleteTasks(ids, getUsername()));
    }

    /**
     * 发布计划 DRAFT→PUBLISHED：无任务或任务日期越出展望期时拒绝
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:publish')")
    @Log(title = "PMC排程发布", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable Long id)
    {
        scheduleService.publishPlan(id, getUsername());
        return success();
    }

    /**
     * 建生产工单：对选中（taskIds）或全部 PENDING 任务建 DRAFT 工单并回写 ORDERED。
     * 只建草稿不下达（下达=releaseMo 锁库存，由计划员决定）；任一失败整批回滚。
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:createOrder')")
    @Log(title = "PMC排程建工单", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/create-order")
    public AjaxResult createOrder(@PathVariable Long id, @RequestBody(required = false) List<Long> taskIds)
    {
        return success(scheduleService.createOrders(id, taskIds, getUsername()));
    }

    /**
     * 排程执行看板（BORY-12-0173，只读聚合）：任务行 + 工单/报工/领料事实 + 派生执行状态与进度。
     * 派生口径见 PmcScheduleExecRules；存量 task_status 原样返回仅作对照，不参与派生、不被回写。
     */
    @PreAuthorize("@ss.hasPermi('pmc:schedule:list')")
    @GetMapping("/exec/list")
    public TableDataInfo execList(@RequestParam(required = false) Long planId,
            @RequestParam(required = false) Long workshopSiteId,
            @RequestParam(required = false) String keyword)
    {
        Page<PmcScheduleExecVO> page = startPage();
        return getDataTable(scheduleExecService.selectExecPage(page, planId, workshopSiteId, keyword));
    }

    /**
     * 派生执行状态漏斗（含 LINK_MISSING/UNKNOWN 独立桶），与监控总览取数同源。
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:list')")
    @GetMapping("/exec/funnel")
    public AjaxResult execFunnel()
    {
        return success(scheduleExecService.execFunnelStats());
    }
}
