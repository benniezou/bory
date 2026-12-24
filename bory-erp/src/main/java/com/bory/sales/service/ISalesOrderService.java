package com.bory.sales.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.domain.vo.SalesOrderImportResult;
import com.bory.sales.domain.vo.SalesOrderImportVO;

/**
 * 销售订单服务
 * <p>
 * 客户履约默认值聚合 → 创建订单（快照+价税+授信）→ 审核 FIFO 锁库预占 →
 * 作废释放预占。库存写路径全部委托 bory-inventory 的预占服务，
 * 本服务只维护销售单据自身状态。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ISalesOrderService
{
    /**
     * 销售订单分页查询
     */
    IPage<SalesOrder> selectOrderPage(Page<SalesOrder> page, SalesOrder query);

    /**
     * 销售订单详情（含明细行）
     */
    SalesOrder selectOrderById(Long id);

    /**
     * 客户履约默认值：联系人、收货地址、税率、付款条件、信用额度、默认仓库
     */
    Map<String, Object> selectCustomerDefaults(Long customerId);

    /**
     * 新建草稿销售订单，单号由编码中心 SALES_ORDER 发放
     */
    Long createOrder(SalesOrder order, String operator);

    /**
     * 审核并锁库：按库存余额 FIFO 建立预占，回写行已预占量与订单预占状态
     */
    void approveOrder(Long id, String operator);

    /**
     * 作废订单：仅未发货可作废，释放全部有效预占
     */
    void cancelOrder(Long id, String operator);

    /**
     * 可用于发货的订单行（未发量 > 0 且行未取消），并回填可核销预占
     */
    List<SalesOrderLine> selectUnshippedLines(Long orderId);

    /**
     * 可创建发货单的订单（已审核 / 部分发货，最多 200 条）
     */
    List<SalesOrder> selectDispatchableOrders();

    /**
     * Excel 导入销售订单（一份文件一张订单，整单原子）。
     * <p>
     * 明细按「客户 + 物料料号」匹配有效合约明细：命中且 import_forbidden=1 直接拦截；
     * 未命中时按配置项 sales.import.contract.mode（STRICT/WARN/OFF）处理。
     * </p>
     *
     * @param rows     Excel 行（订单头字段 + 明细行平铺）
     * @param operator 操作人
     * @return 导入结果；失败时 errors 含行号、料号与原因
     */
    SalesOrderImportResult importOrder(List<SalesOrderImportVO> rows, String operator);
}
