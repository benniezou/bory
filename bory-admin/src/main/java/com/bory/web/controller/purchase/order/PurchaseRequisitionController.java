package com.bory.web.controller.purchase.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.dto.PurchaseApprovalDTO;
import com.bory.purchase.domain.dto.PurchaseConvertDTO;
import com.bory.purchase.service.IPurchaseRequisitionService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购申请Controller
 * <p>
 * 需求入口：草稿/已驳回可改，审批通过后按剩余可转量转草稿订单，转单只生成订单不动订单审批状态。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase/requisition")
public class PurchaseRequisitionController extends BaseController
{
    @Autowired
    private IPurchaseRequisitionService purchaseRequisitionService;

    /**
     * 查询采购申请列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:list')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseRequisition requisition)
    {
        return getDataTable(purchaseRequisitionService.selectRequisitionPage(startPage(), requisition));
    }

    /**
     * 获取采购申请详情（含明细、物料展示字段与剩余可转量）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(purchaseRequisitionService.selectRequisitionById(id));
    }

    /**
     * 新增采购申请（单号由编码中心发号）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:add')")
    @Log(title = "采购申请", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PurchaseRequisition requisition)
    {
        return toAjax(purchaseRequisitionService.insertRequisition(requisition));
    }

    /**
     * 修改采购申请（仅草稿/已驳回且未发生转单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:edit')")
    @Log(title = "采购申请", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PurchaseRequisition requisition)
    {
        return toAjax(purchaseRequisitionService.updateRequisition(requisition));
    }

    /**
     * 删除采购申请（仅草稿/已驳回且未发生转单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:remove')")
    @Log(title = "采购申请", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return AjaxResult.success(purchaseRequisitionService.deleteRequisitionByIds(ids));
    }

    /**
     * 审批通过（通过后才允许转采购订单），意见可选，落审批人/时间并写留痕
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:approve')")
    @Log(title = "采购申请", businessType = BusinessType.UPDATE)
    @PutMapping("/approve/{id}")
    public AjaxResult approve(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseRequisitionService.approveRequisition(id, opinionOf(dto), getUsername()));
    }

    /**
     * 审批驳回（仅草稿/审批中；意见必填）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:reject')")
    @Log(title = "采购申请", businessType = BusinessType.UPDATE)
    @PutMapping("/reject/{id}")
    public AjaxResult reject(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseRequisitionService.rejectRequisition(id, opinionOf(dto), getUsername()));
    }

    /**
     * 撤销审批（仅已通过且未发生转单：把申请拉回草稿重审，历史动作留在流水表）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:withdraw')")
    @Log(title = "采购申请", businessType = BusinessType.UPDATE)
    @PutMapping("/withdraw/{id}")
    public AjaxResult withdraw(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseRequisitionService.withdrawRequisition(id, opinionOf(dto), getUsername()));
    }

    /**
     * 关闭申请（仅已通过且未转完：终止剩余需求，关闭后不可再转单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:close')")
    @Log(title = "采购申请", businessType = BusinessType.UPDATE)
    @PutMapping("/close/{id}")
    public AjaxResult close(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseRequisitionService.closeRequisition(id, opinionOf(dto), getUsername()));
    }

    /**
     * 审批留痕流水（倒序）：每次通过/驳回/撤销/关闭的操作人与意见
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:query')")
    @GetMapping("/approval-records/{id}")
    public AjaxResult approvalRecords(@PathVariable Long id)
    {
        return success(purchaseRequisitionService.selectApprovalRecords(id));
    }

    /**
     * 转采购订单：items 为空按剩余量整单转，只生成草稿订单
     */
    @PreAuthorize("@ss.hasPermi('purchase:requisition:convert')")
    @Log(title = "采购申请转订单", businessType = BusinessType.INSERT)
    @PostMapping("/convert")
    public AjaxResult convert(@Valid @RequestBody PurchaseConvertDTO dto)
    {
        return success(purchaseRequisitionService.convertToOrder(dto));
    }

    /** body 允许整体缺省：approve/withdraw/close 不填意见时按 null 传入，由服务端补默认文案 */
    private static String opinionOf(PurchaseApprovalDTO dto)
    {
        return dto == null ? null : dto.getOpinion();
    }
}
