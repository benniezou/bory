package com.bory.web.controller.production;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.production.domain.MrpPlan;
import com.bory.production.domain.MrpPlanRun;
import com.bory.production.service.IMrpLinkageQueryService;
import com.bory.production.service.IMrpPlanService;
import jakarta.validation.Valid;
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
 * MRP 计划与运算批次Controller
 * <p>
 * 计划是运算的入口：ACTIVE 计划点击「立即运算」同步执行全量净需求运算，
 * 每次生成一条 mrp_plan_run 批次并回填统计；失败批次同样留痕（FAILED + 原因）。
 * 停用计划禁止运算；有批次记录的计划禁止删除（提示改为停用）。
 * 旧入口 POST /production/mrp/run 已下线，运算只能从计划发起以保证批次留痕。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/production/mrp")
public class ProductionMrpPlanController extends BaseController
{
    @Autowired
    private IMrpPlanService mrpPlanService;

    @Autowired
    private IMrpLinkageQueryService linkageQueryService;

    /**
     * 计划分页列表（编号/名称模糊，状态精确），带最近成功批次信息
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:list')")
    @GetMapping("/plan/list")
    public TableDataInfo listPlans(MrpPlan query)
    {
        return getDataTable(mrpPlanService.selectPlanPage(startPage(), query));
    }

    /**
     * 计划详情
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:query')")
    @GetMapping("/plan/{id}")
    public AjaxResult getPlan(@PathVariable Long id)
    {
        return success(mrpPlanService.selectPlanById(id));
    }

    /**
     * 新建计划：计划号由编码中心发号，状态默认 ACTIVE
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:add')")
    @Log(title = "MRP计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan")
    public AjaxResult addPlan(@Valid @RequestBody MrpPlan plan)
    {
        return success(mrpPlanService.createPlan(plan, getUsername()));
    }

    /**
     * 修改计划：名称/状态/展望期/备注；计划号不可改
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:edit')")
    @Log(title = "MRP计划", businessType = BusinessType.UPDATE)
    @PutMapping("/plan")
    public AjaxResult editPlan(@Valid @RequestBody MrpPlan plan)
    {
        mrpPlanService.updatePlan(plan, getUsername());
        return success();
    }

    /**
     * 删除计划：有批次记录或正在运算的计划拒绝删除
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:remove')")
    @Log(title = "MRP计划", businessType = BusinessType.DELETE)
    @DeleteMapping("/plan/{ids}")
    public AjaxResult removePlans(@PathVariable Long[] ids)
    {
        mrpPlanService.deletePlans(ids, getUsername());
        return success();
    }

    /**
     * 立即运算：同步执行全量净需求运算，返回完整批次（含统计与起止时间）
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:plan:run')")
    @Log(title = "MRP计划", businessType = BusinessType.INSERT)
    @PostMapping("/plan/{id}/run")
    public AjaxResult runPlan(@PathVariable Long id)
    {
        return success(mrpPlanService.runPlan(id, getUsername()));
    }

    /**
     * 批次分页列表（按计划/状态过滤，开始时间倒序）
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:run:list')")
    @GetMapping("/run/list")
    public TableDataInfo listRuns(@RequestParam(required = false) Long planId,
            @RequestParam(required = false) String status)
    {
        return getDataTable(mrpPlanService.selectRunPage(startPage(), planId, status));
    }

    /**
     * 批次详情（含失败原因）
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:run:query')")
    @GetMapping("/run/{id}")
    public AjaxResult getRun(@PathVariable Long id)
    {
        return success(mrpPlanService.selectRunById(id));
    }

    /**
     * 批次对比：runIdA 为基准、runIdB 为对比，返回物料级 delta 与变化类型
     */
    @PreAuthorize("@ss.hasPermi('production:mrp:compare:list')")
    @GetMapping("/compare")
    public AjaxResult compare(@RequestParam Long runIdA, @RequestParam Long runIdB)
    {
        return success(linkageQueryService.compareBatches(runIdA, runIdB));
    }
}
