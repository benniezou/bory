package com.bory.web.controller.qms.inspection;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.inspection.domain.dto.DefectEntryDTO;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.domain.dto.OrderSubmitDTO;
import com.bory.qms.inspection.domain.dto.ReinspectDTO;
import com.bory.qms.inspection.domain.dto.ResultSaveDTO;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.service.IInspectionExecutionService;

import jakarta.validation.Valid;

/**
 * 检验执行Controller（开始/录入/提交/确认/复检）
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/order")
public class OrderController extends BaseController
{
    @Autowired
    private IInspectionExecutionService executionService;

    /**
     * 执行单分页列表
     */
    @PreAuthorize("@ss.hasPermi('qms:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(InspectionOrder query)
    {
        return getDataTable(executionService.selectPage(startPage(), query));
    }

    /**
     * 执行单详情（含任务、项目快照、实测、缺陷）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(executionService.detail(id));
    }

    /**
     * 开始检验（无进行中执行单则新建轮次）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:start')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PostMapping("/start/{taskId}")
    public AjaxResult start(@PathVariable Long taskId)
    {
        return success(executionService.start(taskId, getUserId()));
    }

    /**
     * 整单保存实测结果（自动判定，人工改判需备注）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:submit')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PutMapping("/results")
    public AjaxResult saveResults(@Valid @RequestBody ResultSaveDTO dto)
    {
        executionService.saveResults(dto, getUserId());
        return success();
    }

    /**
     * 登记缺陷
     */
    @PreAuthorize("@ss.hasPermi('qms:order:submit')")
    @Log(title = "检验执行", businessType = BusinessType.INSERT)
    @PostMapping("/defect")
    public AjaxResult addDefect(@Valid @RequestBody DefectEntryDTO dto)
    {
        executionService.addDefect(dto, getUserId());
        return success();
    }

    /**
     * 提交检验（按 Ac/Re 聚合判定）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:submit')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id, @Valid @RequestBody(required = false) OrderSubmitDTO dto)
    {
        executionService.submit(id, dto, getUserId());
        return success();
    }

    /**
     * 质量确认（不合格自动生成 NCR 并冻结）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:confirm')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id, @Valid @RequestBody OrderConfirmDTO dto)
    {
        executionService.confirm(id, dto, getUserId());
        return success();
    }

    /**
     * 发起复检（原任务新轮次）
     */
    @PreAuthorize("@ss.hasPermi('qms:order:reinspect')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PostMapping("/reinspect")
    public AjaxResult reinspect(@Valid @RequestBody ReinspectDTO dto)
    {
        return success(executionService.reinspect(dto, getUserId()));
    }

    /**
     * 取消进行中执行单
     */
    @PreAuthorize("@ss.hasPermi('qms:order:cancel')")
    @Log(title = "检验执行", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam String reason)
    {
        executionService.cancelOrder(id, reason, getUserId());
        return success();
    }
}
