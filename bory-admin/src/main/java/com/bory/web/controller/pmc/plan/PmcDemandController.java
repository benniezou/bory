package com.bory.web.controller.pmc.plan;

import jakarta.validation.Valid;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.dto.PmcDemandSaveRequest;
import com.bory.pmc.domain.dto.PmcSalesLineQuery;
import com.bory.pmc.domain.vo.PmcSalesOrderLineVO;
import com.bory.pmc.service.IPmcDemandService;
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
 * PMC 需求池 Controller
 * <p>
 * 状态迁移只暴露 submit（DRAFT→OPEN）与 close（→CLOSED）两个语义动作，
 * 不提供任意改状态接口：PLANNING/PLANNED 属 MPS/排程侧口径，需求池写它们会绕过 pegging 校验。
 * 权限串全部取自 sql/pmc/04_pmc_v1_menu.sql 的 pmc:demand:* 按钮；
 * 项目下拉按 list 权限放行的原因是它服务于新建页（各来源通用），不属于导入专属动作。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/demand")
public class PmcDemandController extends BaseController
{
    @Autowired
    private IPmcDemandService pmcDemandService;

    /**
     * 需求单分页列表：单号模糊，来源/状态/优先级精确，需求交期区间；带明细行数与数量合计
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) String demandNo,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer priority,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate requiredFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate requiredTo)
    {
        return getDataTable(pmcDemandService.selectDemandPage(startPage(), demandNo, sourceType, status,
                priority, requiredFrom, requiredTo));
    }

    /**
     * 需求单详情（头 + 明细行）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:query')")
    @GetMapping("/{id}")
    public AjaxResult getDetail(@PathVariable Long id)
    {
        return success(pmcDemandService.selectDemandById(id));
    }

    /**
     * 新建需求单（项目/手工/预测来源，销售来源走导入）；单号由编码中心发号，状态 DRAFT
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:add')")
    @Log(title = "需求池", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PmcDemandSaveRequest request)
    {
        return success(pmcDemandService.createDemand(request, getUsername()));
    }

    /**
     * 修改需求单：仅 DRAFT/OPEN；销售来源单据只改头字段（优先级/备注）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:edit')")
    @Log(title = "需求池", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmcDemandSaveRequest request)
    {
        pmcDemandService.updateDemand(request, getUsername());
        return success();
    }

    /**
     * 提交待计划：DRAFT→OPEN（语义动作，非通用改状态）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:edit')")
    @Log(title = "需求池", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id)
    {
        pmcDemandService.submitDemand(id, getUsername());
        return success();
    }

    /**
     * 关闭需求单：头行置 CLOSED；明细行已被 MPS 分配则拒绝（走计划变更）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:close')")
    @Log(title = "需求池", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/close")
    public AjaxResult close(@PathVariable Long id)
    {
        pmcDemandService.closeDemand(id, getUsername());
        return success();
    }

    /**
     * 删除需求单（逻辑删）：仅草稿，且行未被计划引用
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:remove')")
    @Log(title = "需求池", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        pmcDemandService.deleteDemands(ids, getUsername());
        return success();
    }

    /**
     * 可导入的销售订单行分页（已审核/部分发货订单、行未关闭、净待交付量>0）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:import')")
    @GetMapping("/sales-lines")
    public TableDataInfo salesLines(PmcSalesLineQuery query)
    {
        Page<PmcSalesOrderLineVO> page = startPage();
        return getDataTable(pmcDemandService.selectImportableSalesLines(page, query));
    }

    /**
     * 项目下拉（新建 PROJECT 来源需求单时使用）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:list')")
    @GetMapping("/projects")
    public AjaxResult projects(@RequestParam(required = false) String keyword)
    {
        return success(pmcDemandService.selectProjectOptions(keyword));
    }

    /**
     * 从销售订单导入：一张销售订单生成一张 DRAFT 需求单；
     * 返回 新增单据数/新增行数/跳过行数（重复勾选的 source_line_id 计入跳过）
     */
    @PreAuthorize("@ss.hasPermi('pmc:demand:import')")
    @Log(title = "需求池", businessType = BusinessType.INSERT)
    @PostMapping("/import")
    public AjaxResult importSalesLines(@Valid @RequestBody PmcDemandSaveRequest.ImportRequest request)
    {
        if (request == null)
        {
            pmcDemandService.importFromSalesLines(null, null, null, getUsername());
            return success();
        }
        return success(pmcDemandService.importFromSalesLines(request.getLineIds(), request.getPriority(),
                request.getRemark(), getUsername()));
    }
}
