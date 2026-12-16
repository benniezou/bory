package com.bory.web.controller.purchase.order;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.dto.PurchaseApprovalDTO;
import com.bory.purchase.domain.dto.PurchaseOrderChangeDTO;
import com.bory.purchase.service.IPurchaseOrderService;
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
 * 采购订单Controller
 * <p>
 * 订单是采购中枢：表单只写业务字段，单号/金额/执行状态由服务端计算，
 * 审批生效后才允许收货，关闭后不再允许收货与作废收货单。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase/order")
public class PurchaseOrderController extends BaseController
{
    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    /**
     * 查询采购订单列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseOrder order)
    {
        return getDataTable(purchaseOrderService.selectOrderPage(startPage(), order));
    }

    /**
     * 获取采购订单详情（含明细、物料与供应商展示字段）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(purchaseOrderService.selectOrderById(id));
    }

    /**
     * 新增采购订单（单号由编码中心发号，金额按行重算）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:add')")
    @Log(title = "采购订单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "采购订单正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PurchaseOrder order)
    {
        return success(purchaseOrderService.createOrder(order));
    }

    /**
     * 修改采购订单（仅草稿/已驳回，已收货明细不可删除、订购量不可小于已收货量）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:edit')")
    @Log(title = "采购订单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PurchaseOrder order)
    {
        return toAjax(purchaseOrderService.updateOrder(order));
    }

    /**
     * 删除采购订单（仅草稿/已驳回且无收货记录）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:remove')")
    @Log(title = "采购订单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return AjaxResult.success(purchaseOrderService.deleteOrderByIds(ids));
    }

    /**
     * 提交采购订单变更申请（仅已生效未关闭订单；冻结前后快照，审批通过前不改订单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:change')")
    @Log(title = "采购订单变更", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "采购订单变更申请正在提交，请勿重复提交")
    @PostMapping("/change")
    public AjaxResult submitChange(@Valid @RequestBody PurchaseOrderChangeDTO dto)
    {
        return success(purchaseOrderService.submitOrderChange(dto, getUsername()));
    }

    /**
     * 变更审批通过（按变更快照回写订单头与明细，留变更历史）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:approve')")
    @Log(title = "采购订单变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单变更审批正在处理，请勿重复提交")
    @PutMapping("/change/approve/{id}")
    public AjaxResult approveChange(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseOrderService.approveOrderChange(id, opinionOf(dto), getUsername()));
    }

    /**
     * 变更审批驳回（仅审批中；意见必填；不改动订单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:reject')")
    @Log(title = "采购订单变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单变更驳回正在处理，请勿重复提交")
    @PutMapping("/change/reject/{id}")
    public AjaxResult rejectChange(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseOrderService.rejectOrderChange(id, opinionOf(dto), getUsername()));
    }

    /**
     * 变更历史（按采购订单倒序）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:query')")
    @GetMapping("/change/records/{poId}")
    public AjaxResult changeRecords(@PathVariable Long poId)
    {
        return success(purchaseOrderService.selectOrderChanges(poId));
    }

    /**
     * 变更单详情
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:query')")
    @GetMapping("/change/{id}")
    public AjaxResult changeInfo(@PathVariable Long id)
    {
        return success(purchaseOrderService.selectOrderChangeById(id));
    }

    /**
     * 审批生效（生效后才允许收货），意见可选，落审批人/时间并写留痕
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:approve')")
    @Log(title = "采购订单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单审批正在处理，请勿重复提交")
    @PutMapping("/approve/{id}")
    public AjaxResult approve(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseOrderService.approveOrder(id, opinionOf(dto), getUsername()));
    }

    /**
     * 审批驳回（仅草稿/审批中；意见必填，驳回后订单回到可修改/可删除区）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:reject')")
    @Log(title = "采购订单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单驳回正在处理，请勿重复提交")
    @PutMapping("/reject/{id}")
    public AjaxResult reject(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseOrderService.rejectOrder(id, opinionOf(dto), getUsername()));
    }

    /**
     * 撤销审批（仅已生效且未发生收货：把订单拉回草稿重审，历史动作留在流水表）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:withdraw')")
    @Log(title = "采购订单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "采购订单撤销正在处理，请勿重复提交")
    @PutMapping("/withdraw/{id}")
    public AjaxResult withdraw(@PathVariable Long id,
            @RequestBody(required = false) @Valid PurchaseApprovalDTO dto)
    {
        return toAjax(purchaseOrderService.withdrawOrder(id, opinionOf(dto), getUsername()));
    }

    /**
     * 关闭订单（关闭后不再允许收货/作废收货单）
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:close')")
    @Log(title = "采购订单", businessType = BusinessType.UPDATE)
    @PutMapping("/close/{id}")
    public AjaxResult close(@PathVariable Long id)
    {
        return toAjax(purchaseOrderService.closeOrder(id));
    }

    /**
     * 审批留痕流水（倒序）：每次通过/驳回/撤销/关闭的操作人与意见
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:query')")
    @GetMapping("/approval-records/{id}")
    public AjaxResult approvalRecords(@PathVariable Long id)
    {
        return success(purchaseOrderService.selectApprovalRecords(id));
    }

    /**
     * 收货页选择器：仅已生效且未关闭的订单
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:add')")
    @GetMapping("/options")
    public AjaxResult options(String poNo)
    {
        return success(purchaseOrderService.selectOrderOptions(poNo));
    }

    /** body 允许整体缺省：approve/withdraw 不填意见时按 null 传入，由服务端补默认文案 */
    private static String opinionOf(PurchaseApprovalDTO dto)
    {
        return dto == null ? null : dto.getOpinion();
    }
}
