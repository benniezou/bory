package com.bory.web.controller.qms;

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
import com.bory.qms.domain.dto.QmsDtos.ActionCompleteDTO;
import com.bory.qms.domain.dto.QmsDtos.DispositionApproveDTO;
import com.bory.qms.domain.dto.QmsDtos.DispositionCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.NcrCreateDTO;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.service.INonconformanceService;

import jakarta.validation.Valid;

/**
 * 不合格品（NCR）Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/ncr")
public class QmsNcrController extends BaseController
{
    @Autowired
    private INonconformanceService nonconformanceService;

    @PreAuthorize("@ss.hasPermi('qms:ncr:list')")
    @GetMapping("/list")
    public TableDataInfo list(Nonconformance query)
    {
        return getDataTable(nonconformanceService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:ncr:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(nonconformanceService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:ncr:add')")
    @Log(title = "不合格品", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody NcrCreateDTO dto)
    {
        return success(nonconformanceService.create(dto, getUserId()));
    }

    /**
     * 新增处置决定
     */
    @PreAuthorize("@ss.hasPermi('qms:disposition:add')")
    @Log(title = "不合格品处置", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/dispositions")
    public AjaxResult addDisposition(@PathVariable Long id, @Valid @RequestBody DispositionCreateDTO dto)
    {
        dto.setNcrId(id);
        return success(nonconformanceService.addDisposition(dto, getUserId()));
    }

    /**
     * 处置决定审批
     */
    @PreAuthorize("@ss.hasPermi('qms:disposition:approve')")
    @Log(title = "不合格品处置", businessType = BusinessType.UPDATE)
    @PostMapping("/dispositions/approve")
    public AjaxResult approveDisposition(@Valid @RequestBody DispositionApproveDTO dto)
    {
        nonconformanceService.approveDisposition(dto, getUserId());
        return success();
    }

    /**
     * 新增处置执行记录
     */
    @PreAuthorize("@ss.hasPermi('qms:action:add')")
    @Log(title = "不合格品处置", businessType = BusinessType.INSERT)
    @PostMapping("/dispositions/{id}/actions")
    public AjaxResult addAction(@PathVariable Long id)
    {
        return success(nonconformanceService.addAction(id, getUserId()));
    }

    /**
     * 完成处置执行
     */
    @PreAuthorize("@ss.hasPermi('qms:action:complete')")
    @Log(title = "不合格品处置", businessType = BusinessType.UPDATE)
    @PostMapping("/actions/complete")
    public AjaxResult completeAction(@Valid @RequestBody ActionCompleteDTO dto)
    {
        nonconformanceService.completeAction(dto, getUserId());
        return success();
    }

    /**
     * 关闭不合格单（数量闭合 + 无活动冻结）
     */
    @PreAuthorize("@ss.hasPermi('qms:ncr:close')")
    @Log(title = "不合格品", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable Long id)
    {
        nonconformanceService.close(id, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:ncr:edit')")
    @Log(title = "不合格品", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam String reason)
    {
        nonconformanceService.cancel(id, reason, getUserId());
        return success();
    }
}
