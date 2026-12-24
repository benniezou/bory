package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.InvOutsideStock;
import com.bory.outsource.domain.InvOutsideTransaction;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.dto.OutsideStockSegment;
import com.bory.outsource.domain.support.OutsideCostCalculator;
import com.bory.outsource.mapper.InvOutsideStockMapper;
import com.bory.outsource.mapper.InvOutsideTransactionMapper;
import com.bory.outsource.service.OutsideStockDomainService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 外协仓台账引擎实现。
 * <p>写路径秩序：先按幂等键预检 / 先汇总校验再逐行扣减，再改余额、再写流水；
 * 流水幂等键冲突时抛 {@code OS_OUTSIDE_STOCK_TXN_DUP} 让事务整体回滚（fail-loud），
 * 避免「库存已改、流水被吞」的静默不一致。库存行的行锁由 Mapper 的 FOR UPDATE 提供。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsideStockDomainServiceImpl implements OutsideStockDomainService
{
    private static final String DIRECTION_IN = "IN";
    private static final String DIRECTION_OUT = "OUT";

    @Autowired
    private InvOutsideStockMapper stockMapper;

    @Autowired
    private InvOutsideTransactionMapper txnMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public Long receiveIn(OutsideStockCommand cmd)
    {
        requireCommand(cmd);
        if (nz(cmd.getQty()).signum() <= 0)
        {
            throw new ServiceException("OS_OUTSIDE_STOCK_QTY_INVALID: 入仓数量必须大于0");
        }
        String idempotentKey = buildIdempotentKey(cmd, 1);
        InvOutsideTransaction existing = txnMapper.selectByIdempotentKey(idempotentKey);
        if (existing != null)
        {
            return existing.getId();
        }
        InvOutsideStock stock = stockMapper.selectByKeyForUpdate(cmd.getWarehouseSiteId(), cmd.getSupplierId(),
                // 外协仓台账按单据批次分维，与 ERP 结存的 is_batch 口径刻意双轨（BORY-12-0323 裁定：外协仓不动）
                cmd.getMaterialId(), nvl(cmd.getLotNo()), locationOf(cmd));
        BigDecimal beforeQty = stock == null ? BigDecimal.ZERO : nz(stock.getQty());
        BigDecimal beforeCost = stock == null ? BigDecimal.ZERO : nz(stock.getUnitCost());
        if (stock == null)
        {
            stock = new InvOutsideStock();
            stock.setWarehouseSiteId(cmd.getWarehouseSiteId());
            stock.setSupplierId(cmd.getSupplierId());
            stock.setMaterialId(cmd.getMaterialId());
            stock.setMaterialCode(cmd.getMaterialCode());
            stock.setMaterialName(cmd.getMaterialName());
            stock.setSpecModel(cmd.getSpecModel());
            stock.setUnitId(cmd.getUnitId());
            stock.setUnitName(cmd.getUnitName());
            stock.setLotNo(nvl(cmd.getLotNo()));
            stock.setLocationSiteId(locationOf(cmd));
            stock.setQty(nz(cmd.getQty()));
            stock.setUnitCost(nz(cmd.getUnitCost()));
            stock.setInboundTime(new Date());
            stock.setLastTxnNo(cmd.getBizNo());
            stock.setVersion(0);
            stock.setCreateBy(cmd.getOperator());
            stockMapper.insert(stock);
        }
        else
        {
            stock.setQty(beforeQty.add(nz(cmd.getQty())));
            stock.setUnitCost(OutsideCostCalculator.movingAverage(beforeQty, beforeCost, cmd.getQty(),
                    cmd.getUnitCost()));
            if (beforeQty.signum() == 0)
            {
                stock.setInboundTime(new Date());
            }
            stock.setLastTxnNo(cmd.getBizNo());
            stock.setVersion(stock.getVersion() == null ? 1 : stock.getVersion() + 1);
            stock.setUpdateBy(cmd.getOperator());
            stockMapper.updateById(stock);
        }
        return writeTxn(cmd, stock, nz(cmd.getQty()), nz(cmd.getUnitCost()), beforeQty, stock.getQty(), 1,
                DIRECTION_IN);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public List<OutsideStockSegment> deductFifo(OutsideStockCommand cmd)
    {
        requireCommand(cmd);
        List<InvOutsideStock> rows = stockMapper.selectFifoForUpdate(cmd.getWarehouseSiteId(),
                cmd.getSupplierId(), cmd.getMaterialId());
        return deduct(cmd, rows);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public List<OutsideStockSegment> deductByLot(OutsideStockCommand cmd)
    {
        requireCommand(cmd);
        List<InvOutsideStock> rows = stockMapper.selectByLotForUpdate(cmd.getWarehouseSiteId(),
                cmd.getSupplierId(), cmd.getMaterialId(), nvl(cmd.getLotNo()));
        return deduct(cmd, rows);
    }

    /**
     * 先汇总校验可用量，再逐行扣减并写 OUT 流水；校验失败时不改任何余额。
     */
    private List<OutsideStockSegment> deduct(OutsideStockCommand cmd, List<InvOutsideStock> rows)
    {
        if (nz(cmd.getQty()).signum() <= 0)
        {
            throw new ServiceException("OS_OUTSIDE_STOCK_QTY_INVALID: 扣减数量必须大于0");
        }
        BigDecimal available = BigDecimal.ZERO;
        for (InvOutsideStock row : rows)
        {
            available = available.add(nz(row.getQty()));
        }
        if (available.compareTo(nz(cmd.getQty())) < 0)
        {
            throw new ServiceException("OS_OUTSIDE_STOCK_SHORT: 外协仓物料[" + cmd.getMaterialCode()
                    + "]可用量不足，需要 " + cmd.getQty().toPlainString() + "，可用 " + available.toPlainString());
        }
        BigDecimal remaining = nz(cmd.getQty());
        int seq = 0;
        List<OutsideStockSegment> segments = new ArrayList<>();
        for (InvOutsideStock row : rows)
        {
            if (remaining.signum() == 0)
            {
                break;
            }
            BigDecimal before = nz(row.getQty());
            BigDecimal take = before.min(remaining);
            row.setQty(before.subtract(take));
            row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
            row.setUpdateBy(cmd.getOperator());
            stockMapper.updateById(row);
            seq++;
            Long txnId = writeTxn(cmd, row, take, nz(row.getUnitCost()), before, row.getQty(), seq, DIRECTION_OUT);
            segments.add(new OutsideStockSegment(txnId, row.getLotNo(), row.getLocationSiteId(), take,
                    nz(row.getUnitCost())));
            remaining = remaining.subtract(take);
        }
        return segments;
    }

    /**
     * 写一条台账流水；插入前已预设全部 NOT NULL 字段。
     * <p>INSERT IGNORE 命中幂等键（并发重放或调用方复用 docLineId）时抛错让事务整体回滚，
     * 避免「库存已改、流水被吞」的静默不一致；正常重放由 receiveIn 的预检先行拦截。</p>
     */
    private Long writeTxn(OutsideStockCommand cmd, InvOutsideStock stock, BigDecimal qty, BigDecimal unitCost,
            BigDecimal beforeQty, BigDecimal afterQty, int seq, String direction)
    {
        String idempotentKey = buildIdempotentKey(cmd, seq);
        InvOutsideTransaction txn = new InvOutsideTransaction();
        txn.setId(IdWorker.getId());
        txn.setIdempotentKey(idempotentKey);
        txn.setTxnType(cmd.getTxnType());
        txn.setDirection(direction);
        txn.setWarehouseSiteId(stock.getWarehouseSiteId());
        txn.setSupplierId(stock.getSupplierId());
        txn.setMaterialId(stock.getMaterialId());
        txn.setMaterialCode(stock.getMaterialCode());
        txn.setMaterialName(stock.getMaterialName());
        txn.setLotNo(stock.getLotNo());
        txn.setLocationSiteId(stock.getLocationSiteId());
        txn.setQty(qty);
        txn.setUnitCost(unitCost);
        txn.setBeforeQty(beforeQty);
        txn.setAfterQty(afterQty);
        txn.setBizType(cmd.getBizType());
        txn.setBizNo(cmd.getBizNo());
        txn.setDocId(cmd.getDocId());
        txn.setDocLineId(cmd.getDocLineId());
        txn.setOperator(cmd.getOperator());
        txn.setTxnTime(new Date());
        txn.setCreateBy(cmd.getOperator());
        int inserted = txnMapper.insertIgnore(txn);
        if (inserted > 0)
        {
            return txn.getId();
        }
        throw new ServiceException("OS_OUTSIDE_STOCK_TXN_DUP: 该单据行已生成过外协仓流水，请刷新后重新操作")
                .setDetailMessage("幂等键冲突[" + idempotentKey + "]");
    }

    /**
     * 幂等键：bizType:bizNo:docLineId:txnType:seq（docLineId 空记 0）。
     */
    private static String buildIdempotentKey(OutsideStockCommand cmd, int seq)
    {
        return nvl(cmd.getBizType()) + ":" + nvl(cmd.getBizNo()) + ":"
                + (cmd.getDocLineId() == null ? "0" : cmd.getDocLineId()) + ":" + nvl(cmd.getTxnType()) + ":" + seq;
    }

    private static void requireCommand(OutsideStockCommand cmd)
    {
        if (cmd == null)
        {
            throw new ServiceException("OS_OUTSIDE_STOCK_CMD_REQUIRED: 台账命令不能为空");
        }
        if (nvl(cmd.getBizType()).isEmpty() || nvl(cmd.getBizNo()).isEmpty() || nvl(cmd.getTxnType()).isEmpty()
                || cmd.getWarehouseSiteId() == null || cmd.getSupplierId() == null || cmd.getMaterialId() == null)
        {
            throw new ServiceException("OS_OUTSIDE_STOCK_CMD_INCOMPLETE: 台账命令缺少 bizType/bizNo/txnType/仓库/供应商/物料");
        }
    }

    private static Long locationOf(OutsideStockCommand cmd)
    {
        return cmd.getLocationSiteId() == null ? 0L : cmd.getLocationSiteId();
    }

    private static String nvl(String v)
    {
        return v == null ? "" : v;
    }

    private static BigDecimal nz(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
