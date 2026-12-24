package com.bory.web.controller.sales.order;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.vo.SalesOrderImportVO;
import com.bory.sales.service.ISalesOrderService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 销售订单Controller
 * <p>
 * 客户履约默认值 → 建单（价税+授信）→ 审核锁库（FIFO 预占）→ 作废释放预占；
 * 库存写路径全部委托 bory-inventory，本控制器只做销售单据流转。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/sales/order")
public class SalesOrderController extends BaseController
{
    @Autowired
    private ISalesOrderService salesOrderService;

    /**
     * 销售订单分页列表
     */
    @PreAuthorize("@ss.hasPermi('sales:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(SalesOrder order)
    {
        return getDataTable(salesOrderService.selectOrderPage(startPage(), order));
    }

    /**
     * 客户履约默认值：联系人、收货地址、税率、付款条件、信用额度、默认仓库
     */
    @PreAuthorize("@ss.hasPermi('sales:order:query')")
    @GetMapping("/customer-defaults/{customerId}")
    public AjaxResult customerDefaults(@PathVariable Long customerId)
    {
        return success(salesOrderService.selectCustomerDefaults(customerId));
    }

    /**
     * 可发货订单选项（已审核 / 部分发货，最多 200 条）
     */
    @PreAuthorize("@ss.hasPermi('sales:delivery:add')")
    @GetMapping("/dispatchable")
    public AjaxResult dispatchable()
    {
        return success(salesOrderService.selectDispatchableOrders());
    }

    /**
     * 销售订单详情（含明细行与未发量）
     */
    @PreAuthorize("@ss.hasPermi('sales:order:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(salesOrderService.selectOrderById(id));
    }

    /**
     * 可发货行：未发量 > 0 且行未取消
     */
    @PreAuthorize("@ss.hasPermi('sales:order:query')")
    @GetMapping("/{id}/unshipped-lines")
    public AjaxResult unshippedLines(@PathVariable Long id)
    {
        return success(salesOrderService.selectUnshippedLines(id));
    }

    /**
     * 新建草稿销售订单（单号由编码中心 SALES_ORDER 发放）
     */
    @PreAuthorize("@ss.hasPermi('sales:order:add')")
    @Log(title = "销售订单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SalesOrder order)
    {
        return success(salesOrderService.createOrder(order, getUsername()));
    }

    /**
     * 导入销售订单（一份 Excel 一张订单，整单原子；失败返回逐行错误）
     */
    @PreAuthorize("@ss.hasPermi('sales:order:import')")
    @Log(title = "销售订单", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file) throws Exception
    {
        ExcelUtil<SalesOrderImportVO> util = new ExcelUtil<>(SalesOrderImportVO.class);
        return success(salesOrderService.importOrder(util.importExcel(file.getInputStream()), getUsername()));
    }

    /**
     * 下载销售订单导入模板
     */
    @PreAuthorize("@ss.hasPermi('sales:order:import')")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<SalesOrderImportVO> util = new ExcelUtil<>(SalesOrderImportVO.class);
        util.importTemplateExcel(response, "销售订单导入模板");
    }

    /**
     * 审核并锁库：按库存余额 FIFO 建立预占
     */
    @PreAuthorize("@ss.hasPermi('sales:order:approve')")
    @Log(title = "销售订单", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public AjaxResult approve(@PathVariable Long id)
    {
        salesOrderService.approveOrder(id, getUsername());
        return success();
    }

    /**
     * 作废订单：释放全部有效预占
     */
    @PreAuthorize("@ss.hasPermi('sales:order:cancel')")
    @Log(title = "销售订单", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        salesOrderService.cancelOrder(id, getUsername());
        return success();
    }
}
