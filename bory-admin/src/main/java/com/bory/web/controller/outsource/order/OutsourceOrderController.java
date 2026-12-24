package com.bory.web.controller.outsource.order;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.dto.OsOrderFromDemandDTO;
import com.bory.outsource.domain.dto.OsOrderSaveDTO;
import com.bory.outsource.service.IOutsourceOrderService;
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
 * 委外订单 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/orders")
public class OutsourceOrderController extends BaseController
{
    @Autowired
    private IOutsourceOrderService orderService;

    /**
     * 订单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsOrder query)
    {
        return getDataTable(orderService.selectOrderPage(startPage(), query));
    }

    /**
     * 订单聚合详情（头+明细+工序+用料+模具+变更）
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(orderService.selectOrderDetail(id));
    }

    /**
     * 新建草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:add')")
    @Log(title = "委外订单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "委外订单正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsOrderSaveDTO dto)
    {
        return success(orderService.saveOrder(dto, getUsername()));
    }

    /**
     * 修改草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:edit')")
    @Log(title = "委外订单", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody OsOrderSaveDTO dto)
    {
        dto.setId(id);
        return success(orderService.saveOrder(dto, getUsername()));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:remove')")
    @Log(title = "委外订单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        orderService.removeOrder(id, getUsername());
        return success();
    }

    /**
     * 工单/MRP 建议一键建单
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:fromDemand')")
    @Log(title = "委外订单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "委外订单正在按需求建单，请勿重复提交")
    @PostMapping("/from-demand")
    public AjaxResult fromDemand(@Valid @RequestBody OsOrderFromDemandDTO dto)
    {
        return success(orderService.createFromDemand(dto, getUsername()));
    }

    /**
     * 审核
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:approve')")
    @Log(title = "委外订单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        orderService.approveOrder(id, getUsername());
        return success();
    }

    /**
     * 取消
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:cancel')")
    @Log(title = "委外订单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id)
    {
        orderService.cancelOrder(id, getUsername());
        return success();
    }

    /**
     * 三清预览
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:query')")
    @GetMapping("/{id}/close-check")
    public AjaxResult closeCheck(@PathVariable Long id)
    {
        return success(orderService.checkClose(id));
    }

    /**
     * 结案
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:close')")
    @Log(title = "委外订单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable Long id)
    {
        orderService.closeOrder(id, getUsername());
        return success();
    }
}
