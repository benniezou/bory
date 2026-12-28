package com.bory.web.controller.sales.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.sales.domain.SalesDelivery;
import com.bory.sales.service.ISalesDeliveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 销售发货单Controller
 * <p>
 * 按订单未发量建单（自动匹配审核预占）→ 过账生成 SALES_OUT 出库单并核销预占；
 * 仅待拣货状态可改量/作废，已出库需走红冲（红字回补库存并回滚订单已发数量）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/sales/delivery")
public class SalesDeliveryController extends BaseController
{
    @Autowired
    private ISalesDeliveryService salesDeliveryService;

    /**
     * 发货单分页列表
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:list')")
    @GetMapping("/list")
    public TableDataInfo list(SalesDelivery delivery)
    {
        return getDataTable(salesDeliveryService.selectDeliveryPage(startPage(), delivery));
    }

    /**
     * 发货单详情（含拣货明细行）
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(salesDeliveryService.selectDeliveryById(id));
    }

    /**
     * 新建待拣货发货单（单号由编码中心 SALES_DELIVERY 发放）
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:add')")
    @Log(title = "销售发货", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "销售发货单正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SalesDelivery delivery)
    {
        return success(salesDeliveryService.createDelivery(delivery, getUsername()));
    }

    /**
     * 修改待拣货发货单（改量）：按未发量重校验后重建明细
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:edit')")
    @Log(title = "销售发货", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody SalesDelivery delivery)
    {
        salesDeliveryService.updateDelivery(delivery.getId(), delivery, getUsername());
        return success();
    }

    /**
     * 过账：生成并过账 SALES_OUT 出库单，回写订单发货进度
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:post')")
    @Log(title = "销售发货", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        int written = salesDeliveryService.postDelivery(id, getUsername());
        return AjaxResult.success("过账成功", written);
    }

    /**
     * 红冲已出库发货单：库存红字回补、恢复预占、回滚订单已发数量。
     * 请求体可选：携带 version 时按单据更新时间做乐观锁校验（冲突返回 409），reason 记录红冲原因。
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:reverse')")
    @Log(title = "销售发货", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id,
            @RequestBody(required = false) SalesDeliveryReverseRequest request)
    {
        String version = request == null ? null : request.getVersion();
        String reason = request == null ? null : request.getReason();
        int written = salesDeliveryService.reverseDelivery(id, version, reason, getUsername());
        return AjaxResult.success("红冲成功", written);
    }

    /**
     * 作废待拣货发货单
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:cancel')")
    @Log(title = "销售发货", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        salesDeliveryService.cancelDelivery(id, getUsername());
        return success();
    }
}
