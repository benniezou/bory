package com.bory.web.controller.pmc;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.service.IPmcMpsService;
import org.springframework.beans.factory.annotation.Autowired;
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
 * PMC 主生产计划（MPS）Controller
 * <p>
 * 一条主线：建计划（定展望期与期间粒度）→ 净需求运算 → 调行计划量 → 审核。
 * 运算覆盖 DRAFT 计划的全部行，可重复执行且结果只由「当前需求池 + 当前供应」决定；
 * 审核后的计划是下游排程的输入，禁止再运算，改动一律走计划变更单。
 * </p>
 * <p>
 * 「下达（RELEASED）」在字典里有值但菜单无按钮权限，本期不提供该动作，
 * 排程切片以 APPROVED 计划为输入。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/mps")
public class PmcMpsController extends BaseController
{
    @Autowired
    private IPmcMpsService mpsService;

    /**
     * 计划分页列表（计划号/名称模糊，状态精确），带行数与净需求合计
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:list')")
    @GetMapping("/list")
    public TableDataInfo listPlans(PmcMpsPlan query)
    {
        return getDataTable(mpsService.selectPlanPage(startPage(), query));
    }

    /**
     * 计划详情
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:query')")
    @GetMapping("/{id}")
    public AjaxResult getPlan(@PathVariable Long id)
    {
        return success(mpsService.selectPlanById(id));
    }

    /**
     * 新建计划：计划号由编码中心 PMC_MPS_PLAN 发号，状态恒为 DRAFT
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:add')")
    @Log(title = "MPS主生产计划", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult addPlan(@Valid @RequestBody PmcMpsPlan plan)
    {
        return success(mpsService.createPlan(plan, getUsername()));
    }

    /**
     * 修改计划：仅 DRAFT，改名称/期间类型/展望期/备注；改完需重算才能保持行与期间口径一致
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:edit')")
    @Log(title = "MPS主生产计划", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult editPlan(@Valid @RequestBody PmcMpsPlan plan)
    {
        mpsService.updatePlan(plan, getUsername());
        return success();
    }

    /**
     * 删除计划：仅 DRAFT 且无已排程/已建单行，连带清理明细行与 pegging 关系
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:remove')")
    @Log(title = "MPS主生产计划", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult removePlans(@PathVariable Long[] ids)
    {
        mpsService.deletePlans(ids, getUsername());
        return success();
    }

    /**
     * 净需求运算：按期间切桶、扣共享供应池、写 pegging 关系并回写需求行状态
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:calc')")
    @Log(title = "MPS净需求运算", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/calc")
    public AjaxResult calc(@PathVariable Long id)
    {
        return success(mpsService.calc(id, getUsername()));
    }

    /**
     * 计划明细行（含每行 pegging 的需求单号）
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:query')")
    @GetMapping("/{id}/lines")
    public AjaxResult listLines(@PathVariable Long id)
    {
        return success(mpsService.selectLinesByPlan(id));
    }

    /**
     * 改行：仅 DRAFT 行，允许改计划生产数量（≥ 0）与备注
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:edit')")
    @Log(title = "MPS计划明细", businessType = BusinessType.UPDATE)
    @PutMapping("/line")
    public AjaxResult editLine(@Valid @RequestBody PmcMpsLine line)
    {
        mpsService.updateLine(line, getUsername());
        return success();
    }

    /**
     * 审核：计划与行 DRAFT → APPROVED，要求至少一行计划数量 &gt; 0
     */
    @PreAuthorize("@ss.hasPermi('pmc:mps:approve')")
    @Log(title = "MPS主生产计划", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        mpsService.approve(id, getUsername());
        return success();
    }
}
