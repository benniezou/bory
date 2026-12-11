package com.bory.outsource.service;

import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;

import java.util.List;

/**
 * 外协仓台账引擎：入仓（移动平均）与出仓（FIFO / 指定批次）的唯一写入口。
 * <p>所有方法在调用方事务内执行；流水按幂等键唯一，库存行加行锁后变更。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface OutsideStockDomainService
{
    /**
     * 入仓：按（仓库/供应商/物料/批次/库位）命中余额行，累加数量并重算移动平均成本。
     * <p>同一来源（bizType+bizNo+docLineId+txnType）重复调用直接返回已有流水，库存不重复累加。</p>
     *
     * @return 本次流水 ID
     * @throws com.bory.common.exception.ServiceException 命令缺必填字段（OS_OUTSIDE_STOCK_CMD_INCOMPLETE）、
     *         数量非正（OS_OUTSIDE_STOCK_QTY_INVALID）、同键流水已存在（OS_OUTSIDE_STOCK_TXN_DUP，需整个事务回滚）
     */
    Long receiveIn(OutsideStockCommand cmd);

    /**
     * FIFO 扣减：按 inbound_time 先入先出，跨批次扣减并返回分段（段携带流水 ID 供上游回写）。
     *
     * @throws com.bory.common.exception.ServiceException 可用量不足（OS_OUTSIDE_STOCK_SHORT，零变更）、
     *         同键流水已存在（OS_OUTSIDE_STOCK_TXN_DUP，需整个事务回滚）
     */
    List<OutsideStockSegment> deductFifo(OutsideStockCommand cmd);

    /**
     * 指定批次扣减：只扣 cmd.lotNo 对应批次，其余规则同 {@link #deductFifo(OutsideStockCommand)}。
     *
     * @throws com.bory.common.exception.ServiceException 可用量不足（OS_OUTSIDE_STOCK_SHORT，零变更）、
     *         同键流水已存在（OS_OUTSIDE_STOCK_TXN_DUP，需整个事务回滚）
     */
    List<OutsideStockSegment> deductByLot(OutsideStockCommand cmd);
}
