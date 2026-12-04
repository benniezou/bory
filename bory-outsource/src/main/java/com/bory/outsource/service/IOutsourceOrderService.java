package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.dto.OsOrderFromDemandDTO;
import com.bory.outsource.domain.dto.OsOrderSaveDTO;
import com.bory.outsource.domain.vo.CloseCheckVO;
import com.bory.outsource.domain.vo.OsOrderDetailVO;

/**
 * 委外订单服务：草稿聚合保存、审核、取消、三清结案、来源建单与执行状态刷新。
 * <p>状态机：DRAFT → APPROVED → IN_PROGRESS → COMPLETED → CLOSED，DRAFT/APPROVED 可取消。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceOrderService
{
    /**
     * 分页查询：供应商/状态/类型/日期范围（params.beginTime/endTime）/关键字（订单号/来源单号）。
     */
    IPage<OsOrder> selectOrderPage(Page<OsOrder> page, OsOrder query);

    /**
     * 聚合详情：订单头 + 明细/工序/用料/模具/变更 + 发料/收货/质检汇总。
     */
    OsOrderDetailVO selectOrderDetail(Long id);

    /**
     * 保存草稿：新建生成订单号，修改仅限草稿；明细/工序/用料/模具整单重建。
     *
     * @return 订单 ID
     * @throws com.bory.common.exception.ServiceException 供应商不存在 / 外协仓未映射 / 收货仓用途不符 / 明细不完整
     */
    Long saveOrder(OsOrderSaveDTO dto, String operator);

    /**
     * 删除草稿：物理删子行，逻辑删明细与订单。
     */
    void removeOrder(Long id, String operator);

    /**
     * 来源建单：生产工单或 MRP 建议生成一张 DRAFT 订单。
     *
     * @return 订单 ID
     */
    Long createFromDemand(OsOrderFromDemandDTO dto, String operator);

    /**
     * 审核草稿：重算行金额与订单汇总，置 APPROVED 并记录审核人。
     */
    void approveOrder(Long id, String operator);

    /**
     * 取消订单：仅 DRAFT/APPROVED，且无已确认发料/收货单据。
     */
    void cancelOrder(Long id, String operator);

    /**
     * 三清校验预览：单清/料清/模归逐项返回，不改变订单状态。
     */
    CloseCheckVO checkClose(Long id);

    /**
     * 结案：锁单后再次三清校验，不通过抛异常并携带明细；通过置 CLOSED。
     */
    void closeOrder(Long id, String operator);

    /**
     * 刷新执行状态与行状态：发料/收货/质检变化后由单据服务调用；已关闭/取消订单不降级。
     */
    void refreshOrderStatus(Long id, String operator);
}
