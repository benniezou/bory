package com.bory.inventory.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;
import com.bory.inventory.domain.dto.ReserveFifoCommand;
import com.bory.inventory.domain.vo.MaterialHeldQty;
import com.bory.inventory.domain.vo.ReserveFifoResult;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 库存分配策略服务实现
 * <p>
 * 锁料顺序固定：候选余额按 (gmt_create, id) 升序，逐行 selectByIdForUpdate 后
 * 按权威可用量计算本行分配量（6 位小数向下截断），再逐行委托 postingService.reserve
 * 建立预占。先锁后算保证不会拿快照可用量超锁，也不会因预占服务校验失败回滚整单。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
@Service
public class InventoryAllocationServiceImpl implements IInventoryAllocationService
{
    /** 库存状态：合格可用 */
    private static final String STATUS_AVAILABLE = "AVAILABLE";

    /** 预占状态：有效 / 部分核销 */
    private static final String RES_ACTIVE = "ACTIVE";

    private static final String RES_PARTIAL = "PARTIAL";

    /**
     * 分配数量精度：inv_balance / inv_reservation 数量列均为 decimal(18,6)
     * （2026-12-11 实测 information_schema），向下截断（宁可少锁不可超锁）
     */
    private static final int QTY_SCALE = 6;

    /** 单据ID IN 查询每批数量 */
    private static final int IN_BATCH = 500;

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(QTY_SCALE);

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private InventoryReservationMapper reservationMapper;

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReserveFifoResult reserveFifo(ReserveFifoCommand command)
    {
        if (command == null)
        {
            throw new ServiceException("锁料命令不能为空");
        }
        ReserveFifoResult result = new ReserveFifoResult();
        BigDecimal locked = ZERO_QTY;
        BigDecimal remaining = nvl(command.getNeedQty());
        List<InventoryBalance> candidates = listAvailableBalancesFifo(command.getMaterialId(),
                command.getWarehouseSiteId());
        // 批次口径与收货/出库两侧一致（BORY-12-0118）：非批次物料只能绑定空批次余额行，
        // 否则锁料绑到历史脏行后，出库按空批次解析余额必然对不上（settleReservation 报不一致）。
        // 命令本身不带批次入参，FIFO 锁料没有「指定批次」语义，故按物料主档 is_batch 单向过滤。
        candidates = retainLotCompatibleCandidates(command.getMaterialId(), candidates);
        for (InventoryBalance candidate : candidates)
        {
            if (remaining.signum() <= 0)
            {
                break;
            }
            InventoryBalance balance = balanceMapper.selectByIdForUpdate(candidate.getId());
            if (balance == null)
            {
                continue;
            }
            BigDecimal alloc = nvl(balance.getAvailableQty()).min(remaining).setScale(QTY_SCALE, RoundingMode.DOWN);
            if (alloc.signum() <= 0)
            {
                continue;
            }
            ReserveCommand reserve = new ReserveCommand();
            reserve.setSourceDocType(command.getSourceDocType());
            reserve.setSourceDocId(command.getSourceDocId());
            reserve.setSourceDocNo(command.getSourceDocNo());
            reserve.setSourceLineId(command.getSourceLineId());
            reserve.setBalanceId(balance.getId());
            reserve.setReservedQty(alloc);
            reserve.setRemark(command.getRemark());
            reserve.setOperator(command.getOperator());
            result.getReservations().add(postingService.reserve(reserve));
            locked = locked.add(alloc);
            remaining = remaining.subtract(alloc);
        }
        result.setLockedQty(locked);
        return result;
    }

    @Override
    public InventoryBalance getBalance(Long balanceId)
    {
        return balanceId == null ? null : balanceMapper.selectById(balanceId);
    }

    @Override
    public InventoryBalance lockBalance(Long materialId, Long warehouseSiteId, Long zoneSiteId, Long locationSiteId,
            String lotNo, String stockStatus)
    {
        return balanceMapper.selectForUpdate(materialId, warehouseSiteId, zoneSiteId, locationSiteId, lotNo, stockStatus);
    }

    @Override
    public InventoryBalance findLatestBalance(Long materialId, Long warehouseSiteId, Long locationSiteId, String lotNo,
            String stockStatus)
    {
        return balanceMapper.selectOne(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, materialId)
                .eq(InventoryBalance::getWarehouseSiteId, warehouseSiteId)
                .eq(InventoryBalance::getLocationSiteId, locationSiteId)
                .eq(InventoryBalance::getLotNo, lotNo)
                .eq(InventoryBalance::getStockStatus, stockStatus)
                .orderByDesc(InventoryBalance::getId)
                .last("LIMIT 1"));
    }

    @Override
    public List<InventoryBalance> listAvailableBalancesFifo(Long materialId, Long warehouseSiteId)
    {
        return balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, materialId)
                .eq(InventoryBalance::getWarehouseSiteId, warehouseSiteId)
                .eq(InventoryBalance::getStockStatus, STATUS_AVAILABLE)
                .gt(InventoryBalance::getAvailableQty, BigDecimal.ZERO)
                .orderByAsc(InventoryBalance::getGmtCreate)
                .orderByAsc(InventoryBalance::getId));
    }

    @Override
    public List<InventoryReservation> listActiveBySourceDoc(String sourceDocType, Long sourceDocId)
    {
        return reservationMapper.selectList(new LambdaQueryWrapper<InventoryReservation>()
                .eq(InventoryReservation::getSourceDocType, sourceDocType)
                .eq(InventoryReservation::getSourceDocId, sourceDocId)
                .in(InventoryReservation::getStatus, RES_ACTIVE, RES_PARTIAL)
                .orderByAsc(InventoryReservation::getGmtCreate)
                .orderByAsc(InventoryReservation::getId));
    }

    @Override
    public List<MaterialHeldQty> sumHeldBySourceDocIds(String sourceDocType, List<Long> sourceDocIds)
    {
        if (!StringUtils.hasText(sourceDocType) || sourceDocIds == null || sourceDocIds.isEmpty())
        {
            return List.of();
        }
        List<Long> ids = sourceDocIds.stream().filter(Objects::nonNull).distinct().toList();
        Map<Long, BigDecimal> merged = new LinkedHashMap<>();
        for (int i = 0; i < ids.size(); i += IN_BATCH)
        {
            List<Long> batch = ids.subList(i, Math.min(i + IN_BATCH, ids.size()));
            for (MaterialHeldQty row : reservationMapper.sumHeldBySourceDocIds(sourceDocType, batch))
            {
                if (row == null || row.getMaterialId() == null || row.getQty() == null)
                {
                    continue;
                }
                merged.merge(row.getMaterialId(), row.getQty(), BigDecimal::add);
            }
        }
        List<MaterialHeldQty> result = new ArrayList<>(merged.size());
        for (Map.Entry<Long, BigDecimal> entry : merged.entrySet())
        {
            MaterialHeldQty row = new MaterialHeldQty();
            row.setMaterialId(entry.getKey());
            row.setQty(entry.getValue());
            result.add(row);
        }
        return result;
    }

    /**
     * 批次口径过滤（BORY-12-0118 锁料侧）：非批次物料（主档 is_batch != "1"，含主档缺失）
     * 只能绑定 lot_no 为空（null 或空串）的余额行，历史脏的带批次余额行一律不锁；
     * 批次物料候选原样返回。判定与取主档写法对齐 PurchaseReceiptServiceImpl 入库侧与
     * InventoryIssueServiceImpl 出库侧（均为 "1".equals(material.getIsBatch()) + MaterialInfoFiller）。
     * reserveFifo 为单物料命令，主档只在循环外取一次，不产生 N+1。
     */
    private List<InventoryBalance> retainLotCompatibleCandidates(Long materialId, List<InventoryBalance> candidates)
    {
        if (candidates == null || candidates.isEmpty() || materialId == null)
        {
            return candidates;
        }
        Material material = materialInfoFiller.loadMaterials(List.of(materialId)).get(materialId);
        if (material != null && "1".equals(material.getIsBatch()))
        {
            return candidates;
        }
        List<InventoryBalance> retained = new ArrayList<>(candidates.size());
        for (InventoryBalance candidate : candidates)
        {
            if (candidate != null && !StringUtils.hasText(candidate.getLotNo()))
            {
                retained.add(candidate);
            }
        }
        return retained;
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value;
    }
}
