package com.bory.web.controller.qc;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcNcrDisposeDTO;
import com.bory.qc.service.IQcNcrService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 不合格品单Controller
 * <p>
 * 评审流为轻量状态流转（OPEN → REVIEWING → DISPOSING → CLOSED），
 * 处置可在任一未关闭状态直接提交；审批动作复用处置权限。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/qc/ncr")
public class QcNcrController extends BaseController
{
    @Autowired
    private IQcNcrService qcNcrService;

    /**
     * 不合格品单分页列表
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:list')")
    @GetMapping("/list")
    public TableDataInfo list(QcNcr ncr)
    {
        return getDataTable(qcNcrService.selectNcrPage(startPage(), ncr));
    }

    /**
     * 顶部统计：各状态数量与未关闭冻结总量
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:list')")
    @GetMapping("/stats")
    public AjaxResult stats()
    {
        return success(qcNcrService.selectStats());
    }

    /**
     * 不合格品单详情
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(qcNcrService.selectNcrById(id));
    }

    /**
     * 提交评审（OPEN → REVIEWING）
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:dispose')")
    @Log(title = "不合格品单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/submit-review")
    public AjaxResult submitReview(@PathVariable Long id)
    {
        qcNcrService.submitReview(id, getUsername());
        return success();
    }

    /**
     * 审批通过（REVIEWING → DISPOSING）
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:dispose')")
    @Log(title = "不合格品单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        qcNcrService.approveReview(id, getUsername());
        return success();
    }

    /**
     * 审批驳回（REVIEWING → OPEN）
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:dispose')")
    @Log(title = "不合格品单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable Long id)
    {
        qcNcrService.rejectReview(id, getUsername());
        return success();
    }

    /**
     * 处置并关闭（库存转换 + 单据关闭同事务）
     */
    @PreAuthorize("@ss.hasPermi('quality:ncr:dispose')")
    @Log(title = "不合格品单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/dispose")
    public AjaxResult dispose(@PathVariable Long id, @RequestBody QcNcrDisposeDTO dto)
    {
        dto.setId(id);
        qcNcrService.dispose(dto, getUsername());
        return success();
    }
}
