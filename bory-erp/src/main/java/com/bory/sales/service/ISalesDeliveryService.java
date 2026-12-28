package com.bory.sales.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.sales.domain.SalesDelivery;

/**
 * 销售发货服务
 * <p>
 * 按订单未发量创建发货单（自动匹配审核阶段建立的预占），过账时生成
 * issue_type=SALES_OUT 的库存出库单并复用出库过账引擎，核销预占后
 * 回写订单行已发数量与订单执行状态。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface ISalesDeliveryService
{
    /**
     * 发货单分页查询
     */
    IPage<SalesDelivery> selectDeliveryPage(Page<SalesDelivery> page, SalesDelivery query);

    /**
     * 发货单详情（含明细行）
     */
    SalesDelivery selectDeliveryById(Long id);

    /**
     * 新建待拣货发货单，单号由编码中心 SALES_DELIVERY 发放
     */
    Long createDelivery(SalesDelivery delivery, String operator);

    /**
     * 修改待拣货发货单数量：仅 DRAFT 可改，按未发量重校验后重建明细
     */
    void updateDelivery(Long id, SalesDelivery delivery, String operator);

    /**
     * 过账：生成并过账 SALES_OUT 出库单，回写发货单与订单执行进度
     *
     * @return 实际写入的库存流水条数；已过账重试返回 0
     */
    int postDelivery(Long id, String operator);

    /**
     * 红冲已过账发货单：库存红字回补、恢复预占、回滚订单行已发数量
     *
     * @return 实际写入的红字流水条数；已红冲重试返回 0
     */
    int reverseDelivery(Long id, String operator);

    /**
     * 红冲已过账发货单（带乐观锁版本与红冲原因）
     *
     * @param id 发货单 ID
     * @param version 客户端所见的单据版本（gmtModified 格式化串），为空时跳过版本校验
     * @param reason 红冲原因
     * @param operator 操作人
     * @return 实际写入的红字流水条数；已红冲重试返回 0
     */
    int reverseDelivery(Long id, String version, String reason, String operator);

    /**
     * 作废：仅待拣货可作废
     */
    void cancelDelivery(Long id, String operator);
}
