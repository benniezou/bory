package com.bory.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryLot;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.*;
import com.bory.inventory.integration.InventoryFreezeGuard;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryLotMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.mapper.InventoryTransactionMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * 库存台账过账实现
 * <p>
 * 写路径固定为：批次（按需建档）→ 余额（行锁 or 新建）→ 流水（幂等键唯一）。
 * 余额行锁用 SELECT ... FOR UPDATE；并发首建同维度余额时靠唯一键兜底，
 * 捕获 DuplicateKeyException 后重新加锁累加，保证不丢数量。
 * </p>
 * <p>
 * 成本口径：入库/盘盈/调入按移动加权更新 unit_cost；出库/盘亏/冲销按当前 unit_cost
 * 记账并回填流水 unit_cost + change_amount。只有 AVAILABLE 状态行维护
 * available_qty = on_hand - reserved - frozen，其余状态行在库即全额可用。
 * </p>
 * <p>
 * 过账事件：每个过账入口在实际写入流水（written &gt; 0）后，同事务同步发布一次
 * {@link BusinessDocumentPostedEvent}，variables 固定为 amount = inAmount - outAmount、
 * inAmount / outAmount（2 位）与 qty（6 位），行金额与流水 change_amount 同式
 * （数量 × 单价，HALF_UP 保留 2 位）。幂等重放全部行被跳过（written == 0）时不发布，
 * 避免下游凭证重复生成；冲销的 sourceType 追加 ":REVERSE"、sourceNo 沿用原单号以区分幂等键。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@Service
public class InventoryPostingServiceImpl implements IInventoryPostingService
{
    /** 库存状态：待检 */
    private static final String STATUS_IQC_PENDING = "IQC_PENDING";

    /** 库存状态：合格可用 */
    private static final String STATUS_AVAILABLE = "AVAILABLE";

    /** 库存状态：质量冻结 */
    private static final String STATUS_HOLD = "HOLD";

    /** 库存状态：检验不合格 */
    private static final String STATUS_REJECTED = "REJECTED";

    /** 库存状态：报废 */
    private static final String STATUS_SCRAP = "SCRAP";

    /**
     * QC 状态搬运合法矩阵（0157 唯一出口收口，BORY-12-0190）。
     * 原则：搬运只能沿"收紧"方向走，或沿有单据背书的"受控放宽"方向走——
     * IQC_PENDING → AVAILABLE / REJECTED 是检验判定的正常结论；
     * IQC_PENDING → SCRAP 是外协检验直接报废（既有调用方 SubcontractPassProcessorImpl），
     * 方向收紧、不构成洗白；AVAILABLE / IQC_PENDING ↔ HOLD 是质量冻结单的联动，
     * 其中搬出 HOLD（→AVAILABLE / →IQC_PENDING）额外要求 QUALITY_RELEASE 事件背书
     * 且不超冻结单核准释放量（{@link InventoryFreezeGuard#assertHoldReleaseAuthorized}，
     * BORY-12-0190），旁路调用方无法把隔离量洗回可用；
     * REJECTED → SCRAP / HOLD 是 NCR 处置。
     * REJECTED → AVAILABLE 刻意不放开：该边必须以让步接收（特采）单据为依据，
     * 而特采流程尚未在 ERP 落地（消费方对 CONCESSION 一律抛错留痕），一旦放开等于
     * 允许一次搬运把不合格隔离库存洗白回可用。特采单据落地后须与矩阵同步重开此边。
     * SCRAP 为终态，任何状态都不允许从 SCRAP 搬出。
     */
    private static final Map<String, Set<String>> QC_STATUS_TRANSITIONS = Map.of(
            STATUS_IQC_PENDING, Set.of(STATUS_AVAILABLE, STATUS_REJECTED, STATUS_HOLD, STATUS_SCRAP),
            STATUS_AVAILABLE, Set.of(STATUS_HOLD),
            STATUS_HOLD, Set.of(STATUS_AVAILABLE, STATUS_IQC_PENDING),
            STATUS_REJECTED, Set.of(STATUS_SCRAP, STATUS_HOLD),
            STATUS_SCRAP, Set.of());

    /** 入库红冲放行状态：采购入库的两种正常落位（0189 收口，其余状态说明货已被质量处置搬走） */
    private static final Set<String> REVERSE_INBOUND_STATUSES = Set.of(STATUS_AVAILABLE, STATUS_IQC_PENDING);

    /** 出库红冲回补放行状态：出库通道合法状态 = AVAILABLE + 命令级白名单的 HOLD（委外不良退修） */
    private static final Set<String> REVERSE_OUTBOUND_STATUSES = Set.of(STATUS_AVAILABLE, STATUS_HOLD);

    /** 地点状态：启用 */
    private static final String SITE_ENABLED = "ENABLED";

    /** 批次状态：正常 */
    private static final String LOT_NORMAL = "NORMAL";

    /** 流水方向：入库 */
    private static final String DIR_IN = "IN";

    /** 流水方向：出库 */
    private static final String DIR_OUT = "OUT";

    /** 单据类型：仓库出库单 */
    private static final String DOC_STOCK_ISSUE = "STOCK_ISSUE";

    /** 单据类型：库存调拨单 */
    private static final String DOC_STOCK_TRANSFER = "STOCK_TRANSFER";

    /** 单据类型：库存盘点单 */
    private static final String DOC_STOCK_COUNT = "STOCK_COUNT";

    /** 单据类型：采购收货单（冲销按原流水定位） */
    private static final String DOC_PURCHASE_RECEIPT = "PURCHASE_RECEIPT";

    /** 单据类型：仓库入库单（生产/退料/其他入库，红冲与采购收货共用入库冲销通道，0161） */
    private static final String DOC_STOCK_RECEIPT = "STOCK_RECEIPT";

    /**
     * 入库红冲支持的单据类型白名单（0161 泛化）：只有采购收货与仓库入库存在
     * 「先入库、后红字 OUT 冲回」的正向链路。红冲必须精确绑定 (docType, docId)，
     * 任何跨类型匹配都可能把另一张同 ID 单据的流水冲掉，属严重风险，一律拒绝。
     */
    private static final Set<String> REVERSIBLE_INBOUND_DOC_TYPES = Set.of(DOC_PURCHASE_RECEIPT, DOC_STOCK_RECEIPT);

    /** 单据类型：QC 检验批（判定后的状态转换） */
    private static final String DOC_QC_INSP_LOT = "QC_INSP_LOT";

    /** 业务类型：QC 状态转换 */
    private static final String BIZ_QC = "QC";

    /** 流水幂等键前缀：QC 检验批 */
    private static final String KEY_QC_INSP = "QC_INSP";

    /** 业务类型：冲销红字 */
    private static final String BIZ_REVERSAL = "REVERSAL";

    /** 编码规则：库存预占 */
    private static final String RULE_RESERVATION = "STOCK_RESERVATION";

    /** 过账事件来源系统：与 FMS 凭证模板 source_system 口径一致 */
    private static final String EVENT_SOURCE_SYSTEM = "ERP";

    /** 冲销事件来源类型后缀：原单据凭证的幂等键是 sourceType 原值，冲销必须与之区分 */
    private static final String EVENT_REVERSE_SUFFIX = ":REVERSE";

    /** 预占状态 */
    private static final String RES_ACTIVE = "ACTIVE";

    private static final String RES_PARTIAL = "PARTIAL";

    private static final String RES_FULFILLED = "FULFILLED";

    private static final String RES_RELEASED = "RELEASED";

    private final InventoryLotMapper lotMapper;

    private final InventoryBalanceMapper balanceMapper;

    private final InventoryTransactionMapper transactionMapper;

    private final InventoryReservationMapper reservationMapper;

    private final SiteMapper siteMapper;

    private final IBusinessCodeService businessCodeService;

    private final ApplicationEventPublisher eventPublisher;

    private final InventoryFreezeGuard freezeGuard;

    public InventoryPostingServiceImpl(InventoryLotMapper lotMapper,
                                       InventoryBalanceMapper balanceMapper,
                                       InventoryTransactionMapper transactionMapper,
                                       InventoryReservationMapper reservationMapper,
                                       SiteMapper siteMapper,
                                       IBusinessCodeService businessCodeService,
                                       ApplicationEventPublisher eventPublisher,
                                       InventoryFreezeGuard freezeGuard)
    {
        this.lotMapper = lotMapper;
        this.balanceMapper = balanceMapper;
        this.transactionMapper = transactionMapper;
        this.reservationMapper = reservationMapper;
        this.siteMapper = siteMapper;
        this.businessCodeService = businessCodeService;
        this.eventPublisher = eventPublisher;
        this.freezeGuard = freezeGuard;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postInbound(InboundCommand command)
    {
        validateCommand(command);

        Site warehouse = requireEnabledSite(command.getWarehouseSiteId(), "入库仓库");
        Map<Long, Site> siteCache = new HashMap<>();
        siteCache.put(warehouse.getId(), warehouse);

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (InboundLine line : command.getLines())
        {
            if (line.getQty() == null || line.getQty().signum() <= 0)
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            String idempotentKey = command.getDocType() + ":" + command.getDocNo() + ":" + lineNo + ":IN";
            if (existsTransaction(idempotentKey))
            {
                continue;
            }

            Site zone = requireChildSite(siteCache, line.getZoneSiteId(), warehouse, "目标库区");
            Site location = requireChildSite(siteCache, line.getLocationSiteId(), zone, "目标库位");

            String lotNo = normalizeLotNo(line.getLotNo());
            long lotId = ensureLot(command.getDocType(), command.getDocNo(), command.getOperator(),
                    line.getMaterialId(), line.getMaterialCode(), lotNo, command.getSupplierId(),
                    line.getSupplierLotNo(), line.getProductionDate(), line.getExpiryDate());
            String targetStatus = line.isIqcRequired() ? STATUS_IQC_PENDING : STATUS_AVAILABLE;
            BigDecimal addQty = scale6(line.getQty());

            InventoryBalance balance = lockOrCreateBalance(command.getDocType(), command.getDocNo(), command.getOperator(),
                    warehouse, zone, location, line.getMaterialId(), line.getMaterialCode(), line.getMaterialName(),
                    line.getSpecModel(), line.getBaseUnitId(), line.getBaseUom(), lotId, lotNo, targetStatus);
            BigDecimal beforeQty = nvl(balance.getOnHandQty());
            BigDecimal afterQty = beforeQty.add(addQty);
            BigDecimal appliedCost = resolveInboundCost(balance, line.getUnitCost());
            BigDecimal newCost = weightedUnitCost(beforeQty, nvl(balance.getUnitCost()), addQty, appliedCost);

            balance.setOnHandQty(afterQty);
            balance.setUnitCost(newCost);
            refreshAvailable(balance);
            touchBalance(balance, command.getDocType(), command.getDocNo(), command.getOperator());
            balanceMapper.updateById(balance);

            transactionMapper.insert(newTransaction(idempotentKey, command.getBizType(), command.getDocType(),
                    command.getDocId(), command.getDocNo(), line.getDocLineId(), command.getSourceDocNo(), balance,
                    DIR_IN, beforeQty, addQty, afterQty, appliedCost, command.getOperator()));
            inAmount = inAmount.add(lineAmount(addQty, appliedCost));
            qtyTotal = qtyTotal.add(addQty);
            written++;
        }
        if (written > 0)
        {
            publishPosted(command.getDocType(), command.getDocId(), command.getDocNo(),
                    bizDateOrToday(command.getBizDate()), command.getOperator(), inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postOutbound(OutboundCommand command)
    {
        validateOutbound(command);

        Site warehouse = requireEnabledSite(command.getWarehouseSiteId(), "出库仓库");
        Map<Long, Site> siteCache = new HashMap<>();
        siteCache.put(warehouse.getId(), warehouse);

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (OutboundLine line : command.getLines())
        {
            if (line.getQty() == null || line.getQty().signum() <= 0)
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            String idempotentKey = command.getDocType() + ":" + command.getDocNo() + ":" + lineNo + ":OUT";
            if (existsTransaction(idempotentKey))
            {
                continue;
            }

            Site zone = requireChildSite(siteCache, line.getZoneSiteId(), warehouse, "出库库区");
            Site location = requireChildSite(siteCache, line.getLocationSiteId(), zone, "出库库位");

            String lotNo = normalizeLotNo(line.getLotNo());
            String stockStatus = statusOrDefault(line.getStockStatus());
            requireIssuableStatus(stockStatus, command.getAllowedStockStatuses(), "出库", lineNo,
                    line.getMaterialCode());
            BigDecimal qty = scale6(line.getQty());

            InventoryBalance balance = balanceMapper.selectForUpdate(line.getMaterialId(), warehouse.getId(),
                    zone.getId(), location.getId(), lotNo, stockStatus);
            if (balance == null)
            {
                throw new ServiceException(sizeError("出库", lineNo, line.getMaterialCode(), lotNo));
            }
            freezeGuard.assertNotHeld(line.getMaterialId(), line.getMaterialCode(), lotNo,
                    warehouse.getId(), location.getId());
            BigDecimal onHand = nvl(balance.getOnHandQty());
            BigDecimal reserved = nvl(balance.getReservedQty());
            BigDecimal settleQty = BigDecimal.ZERO;
            if (line.getReservationId() != null)
            {
                settleQty = settleReservation(line.getReservationId(), balance, qty, command.getOperator());
                if (onHand.compareTo(qty) < 0)
                {
                    throw new ServiceException(sizeError("出库在库量不足", lineNo, line.getMaterialCode(), lotNo));
                }
            }
            else if (effectiveAvailable(balance).compareTo(qty) < 0)
            {
                throw new ServiceException("出库可用量不足：第 " + lineNo + " 行物料[" + text(line.getMaterialCode())
                        + "]可用 " + plain(effectiveAvailable(balance)) + "，本次出库 " + plain(qty)
                        + "（存在预占/冻结时请先释放或指定预占核销）");
            }

            BigDecimal unitCost = nvl(balance.getUnitCost());
            BigDecimal beforeQty = onHand;
            BigDecimal afterQty = onHand.subtract(qty);
            balance.setOnHandQty(afterQty);
            balance.setReservedQty(reserved.subtract(settleQty));
            refreshAvailable(balance);
            touchBalance(balance, command.getDocType(), command.getDocNo(), command.getOperator());
            balanceMapper.updateById(balance);

            transactionMapper.insert(newTransaction(idempotentKey, command.getBizType(), command.getDocType(),
                    command.getDocId(), command.getDocNo(), line.getDocLineId(), command.getSourceDocNo(), balance,
                    DIR_OUT, beforeQty, qty, afterQty, unitCost, command.getOperator()));
            outAmount = outAmount.add(lineAmount(qty, unitCost));
            qtyTotal = qtyTotal.add(qty);
            written++;
        }
        if (written > 0)
        {
            publishPosted(command.getDocType(), command.getDocId(), command.getDocNo(),
                    bizDateOrToday(command.getBizDate()), command.getOperator(), inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postTransfer(TransferCommand command)
    {
        validateTransfer(command);

        Site fromWarehouse = requireEnabledSite(command.getFromWarehouseSiteId(), "调出仓库");
        Site toWarehouse = requireEnabledSite(command.getToWarehouseSiteId(), "调入仓库");
        Map<Long, Site> siteCache = new HashMap<>();
        siteCache.put(fromWarehouse.getId(), fromWarehouse);
        siteCache.put(toWarehouse.getId(), toWarehouse);

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (TransferLine line : command.getLines())
        {
            if (line.getQty() == null || line.getQty().signum() <= 0)
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            String keyOut = DOC_STOCK_TRANSFER + ":" + command.getDocNo() + ":" + lineNo + ":TRANSFER_OUT";
            String keyIn = DOC_STOCK_TRANSFER + ":" + command.getDocNo() + ":" + lineNo + ":TRANSFER_IN";
            if (existsTransaction(keyOut) && existsTransaction(keyIn))
            {
                continue;
            }

            Site fromZone = requireChildSite(siteCache, line.getFromZoneSiteId(), fromWarehouse, "调出库区");
            Site fromLocation = requireChildSite(siteCache, line.getFromLocationSiteId(), fromZone, "调出库位");
            Site toZone = requireChildSite(siteCache, line.getToZoneSiteId(), toWarehouse, "调入库区");
            Site toLocation = requireChildSite(siteCache, line.getToLocationSiteId(), toZone, "调入库位");
            if (fromLocation.getId().equals(toLocation.getId()))
            {
                throw new ServiceException(String.format("第 %d 行调出与调入库位不能相同", lineNo));
            }

            String lotNo = normalizeLotNo(line.getLotNo());
            String stockStatus = statusOrDefault(line.getStockStatus());
            requireIssuableStatus(stockStatus, null, "调拨", lineNo, line.getMaterialCode());
            BigDecimal qty = scale6(line.getQty());

            InventoryBalance fromBalance = balanceMapper.selectForUpdate(line.getMaterialId(), fromWarehouse.getId(),
                    fromZone.getId(), fromLocation.getId(), lotNo, stockStatus);
            if (fromBalance == null)
            {
                throw new ServiceException(sizeError("调出", lineNo, line.getMaterialCode(), lotNo));
            }
            freezeGuard.assertNotHeld(line.getMaterialId(), line.getMaterialCode(), lotNo,
                    fromWarehouse.getId(), fromLocation.getId());
            if (effectiveAvailable(fromBalance).compareTo(qty) < 0)
            {
                throw new ServiceException("调出可用量不足：第 " + lineNo + " 行物料[" + text(line.getMaterialCode())
                        + "]可用 " + plain(effectiveAvailable(fromBalance)) + "，本次调拨 " + plain(qty));
            }

            // 调出腿：按调出余额当前移动加权价记账
            BigDecimal unitCost = nvl(fromBalance.getUnitCost());
            BigDecimal outBefore = nvl(fromBalance.getOnHandQty());
            BigDecimal outAfter = outBefore.subtract(qty);
            fromBalance.setOnHandQty(outAfter);
            refreshAvailable(fromBalance);
            touchBalance(fromBalance, DOC_STOCK_TRANSFER, command.getDocNo(), command.getOperator());
            balanceMapper.updateById(fromBalance);
            transactionMapper.insert(newTransaction(keyOut, command.getBizType(), DOC_STOCK_TRANSFER,
                    command.getDocId(), command.getDocNo(), line.getDocLineId(), null, fromBalance,
                    DIR_OUT, outBefore, qty, outAfter, unitCost, command.getOperator()));

            // 调入腿：批次随行复用，余额按需首建，成本沿用调出价
            long lotId = ensureLot(DOC_STOCK_TRANSFER, command.getDocNo(), command.getOperator(),
                    line.getMaterialId(), line.getMaterialCode(), lotNo, null, null, null, null);
            InventoryBalance toBalance = lockOrCreateBalance(DOC_STOCK_TRANSFER, command.getDocNo(),
                    command.getOperator(), toWarehouse, toZone, toLocation, line.getMaterialId(),
                    line.getMaterialCode(), line.getMaterialName(), line.getSpecModel(), line.getBaseUnitId(),
                    line.getBaseUom(), lotId, lotNo, stockStatus);
            BigDecimal inBefore = nvl(toBalance.getOnHandQty());
            BigDecimal inAfter = inBefore.add(qty);
            BigDecimal inCost = weightedUnitCost(inBefore, nvl(toBalance.getUnitCost()), qty, unitCost);
            toBalance.setOnHandQty(inAfter);
            toBalance.setUnitCost(inCost);
            refreshAvailable(toBalance);
            touchBalance(toBalance, DOC_STOCK_TRANSFER, command.getDocNo(), command.getOperator());
            balanceMapper.updateById(toBalance);
            transactionMapper.insert(newTransaction(keyIn, command.getBizType(), DOC_STOCK_TRANSFER,
                    command.getDocId(), command.getDocNo(), line.getDocLineId(), null, toBalance,
                    DIR_IN, inBefore, qty, inAfter, unitCost, command.getOperator()));
            // 两条腿同价：调入 = 调出，价值不变，故 amount 恒为 0
            BigDecimal legValue = lineAmount(qty, unitCost);
            inAmount = inAmount.add(legValue);
            outAmount = outAmount.add(legValue);
            qtyTotal = qtyTotal.add(qty);
            written += 2;
        }
        if (written > 0)
        {
            publishPosted(DOC_STOCK_TRANSFER, command.getDocId(), command.getDocNo(),
                    bizDateOrToday(command.getBizDate()), command.getOperator(), inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postCountAdjust(CountAdjustCommand command)
    {
        validateCountAdjust(command);

        Site warehouse = requireEnabledSite(command.getWarehouseSiteId(), "盘点仓库");

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (CountAdjustLine line : command.getLines())
        {
            if (line.getActualQty() == null)
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            BigDecimal bookQty = nvl(line.getBookQty());
            BigDecimal actualQty = scale6(line.getActualQty());
            BigDecimal diff = actualQty.subtract(bookQty);
            if (diff.signum() == 0)
            {
                continue;
            }
            boolean gain = diff.signum() > 0;
            String idempotentKey = DOC_STOCK_COUNT + ":" + command.getDocNo() + ":" + lineNo
                    + (gain ? ":COUNT_GAIN" : ":COUNT_LOSS");
            if (existsTransaction(idempotentKey))
            {
                continue;
            }

            InventoryBalance balance = balanceMapper.selectByIdForUpdate(line.getBalanceId());
            if (balance == null)
            {
                throw new ServiceException(String.format("第 %d 行关联的库存余额已不存在，请重新生成盘点明细", lineNo));
            }
            if (!warehouse.getId().equals(balance.getWarehouseSiteId()))
            {
                throw new ServiceException(String.format("第 %d 行库存余额不属于盘点仓库", lineNo));
            }

            BigDecimal qty = diff.abs();
            BigDecimal beforeQty = nvl(balance.getOnHandQty());
            BigDecimal afterQty;
            BigDecimal unitCost;
            String direction;
            if (gain)
            {
                unitCost = line.getUnitCost() == null ? nvl(balance.getUnitCost()) : scale6(line.getUnitCost());
                BigDecimal newCost = weightedUnitCost(beforeQty, nvl(balance.getUnitCost()), qty, unitCost);
                afterQty = beforeQty.add(qty);
                balance.setUnitCost(newCost);
                direction = DIR_IN;
            }
            else
            {
                // 盘亏是核销动作：非 AVAILABLE 行多为质量隔离库存，放行等于绕开处置审批（0189）
                assertDisposalAllowed(balance, Set.of(STATUS_AVAILABLE), "盘亏核销");
                if (effectiveAvailable(balance).compareTo(qty) < 0)
                {
                    throw new ServiceException("盘亏数量超过可用量：第 " + lineNo + " 行可选 " 
                            + plain(effectiveAvailable(balance)) + "，盘亏 " + plain(qty)
                            + "（存在预占/冻结时请先释放）");
                }
                unitCost = nvl(balance.getUnitCost());
                afterQty = beforeQty.subtract(qty);
                direction = DIR_OUT;
            }
            balance.setOnHandQty(afterQty);
            refreshAvailable(balance);
            touchBalance(balance, DOC_STOCK_COUNT, command.getDocNo(), command.getOperator());
            balanceMapper.updateById(balance);

            transactionMapper.insert(newTransaction(idempotentKey, command.getBizType(), DOC_STOCK_COUNT,
                    command.getDocId(), command.getDocNo(), line.getDocLineId(), null, balance,
                    direction, beforeQty, qty, afterQty, unitCost, command.getOperator()));
            // 盘盈记入 inAmount，盘亏记入 outAmount，方向与流水 direction 一致
            if (DIR_IN.equals(direction))
            {
                inAmount = inAmount.add(lineAmount(qty, unitCost));
            }
            else
            {
                outAmount = outAmount.add(lineAmount(qty, unitCost));
            }
            qtyTotal = qtyTotal.add(qty);
            written++;
        }
        if (written > 0)
        {
            publishPosted(DOC_STOCK_COUNT, command.getDocId(), command.getDocNo(),
                    bizDateOrToday(command.getBizDate()), command.getOperator(), inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    /**
     * QC 状态搬运（HOLD/REJECTED/SCRAP 处置的唯一通道，BORY-12-0157/0190）：
     * 命令级先过合法配对矩阵与状态取值枚举；搬出 HOLD 的数量合计先做冻结一致性校验
     * （事件背书 + 冻结单核准释放量，BORY-12-0190）；落库的 OUT/IN 流水在 remark
     * 记录状态对与单据备注作为处置留痕。qm_quality_hold 只读不写：冻结台账唯一写权
     * 在 QMS，释放/取消动作自带审批留痕，ERP 侧靠发件箱消费保持库存侧联动。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int postQcStatusTransition(QcTransitionCommand command)
    {
        // 不发布过账事件：QC 判定只是把数量在同价的两个状态行之间搬运（原行出、目标行入），
        // 总价值不变，对账务没有影响，若发布反而会让下游生成零金额或重复的凭证。
        validateQcTransition(command);
        assertHoldReleaseConsistent(command);

        int written = 0;
        for (QcTransitionLine line : command.getLines())
        {
            if (line.getQty() == null || line.getQty().signum() <= 0)
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            String keyBase = qcKeyBase(command, line, lineNo);
            if (existsTransaction(keyBase + ":OUT"))
            {
                continue;
            }

            InventoryBalance source = balanceMapper.selectByIdForUpdate(line.getSourceBalanceId());
            if (source == null)
            {
                throw new ServiceException(String.format("QC 过账第 %d 行：来源库存余额不存在或已删除", lineNo));
            }
            if (!line.getFromStatus().equals(source.getStockStatus()))
            {
                throw new ServiceException(String.format("QC 过账第 %d 行：库存状态已变化，期望[%s]实际[%s]，请刷新后重试",
                        lineNo, line.getFromStatus(), source.getStockStatus()));
            }
            BigDecimal qty = scale6(line.getQty());
            BigDecimal sourceBefore = nvl(source.getOnHandQty());
            // 搬运上限取可用量口径（BORY-12-0191）：reserved/frozen 是出库与冻结侧的承诺，
            // 不能跟着在库量一起被搬走。AVAILABLE 行即 on_hand - reserved - frozen；
            // 其余状态行台账应无预占/冻结，此处扣减是台账失真时的兜底。
            // 请求量含已预占/冻结部分时整行明确拒绝并给出释放指引，绝不静默部分搬运。
            BigDecimal encumbered = nvl(source.getReservedQty()).max(BigDecimal.ZERO)
                    .add(nvl(source.getFrozenQty()).max(BigDecimal.ZERO));
            BigDecimal movable = sourceBefore.subtract(encumbered);
            if (movable.compareTo(qty) < 0)
            {
                if (encumbered.signum() > 0 && sourceBefore.compareTo(qty) >= 0)
                {
                    throw new ServiceException("QC 过账搬运量含已预占/冻结部分：第 " + lineNo + " 行物料["
                            + text(source.getMaterialCode()) + "]在库 " + plain(sourceBefore)
                            + "，其中预占/冻结 " + plain(encumbered) + "，可搬运 " + plain(movable)
                            + "，本次搬运 " + plain(qty)
                            + "（请先释放对应预占，或改走预占核销出库后再搬运剩余量）");
                }
                throw new ServiceException("QC 过账在库量不足：第 " + lineNo + " 行物料[" + text(source.getMaterialCode())
                        + "]在库 " + plain(sourceBefore) + "，本次转换 " + plain(qty));
            }
            BigDecimal sourceAfter = sourceBefore.subtract(qty);
            source.setOnHandQty(sourceAfter);
            refreshAvailable(source);
            assertAvailableNonNegative(source, lineNo);
            touchBalance(source, DOC_QC_INSP_LOT, command.getInspNo(), command.getOperator());
            balanceMapper.updateById(source);
            // 处置留痕：OUT/IN 两条流水都带状态对与行备注，旁路调用被拒后也能按单号回溯搬运轨迹
            String disposalRemark = qcDisposalRemark(line);
            InventoryTransaction outTx = newTransaction(keyBase + ":OUT", BIZ_QC, DOC_QC_INSP_LOT,
                    command.getInspId(), command.getInspNo(), null, null, source,
                    DIR_OUT, sourceBefore, qty, sourceAfter, nvl(source.getUnitCost()), command.getOperator());
            outTx.setRemark(disposalRemark);
            transactionMapper.insert(outTx);

            InventoryBalance target = lockOrCreateTransitionBalance(source, line.getToStatus(),
                    command.getInspNo(), command.getOperator());
            BigDecimal targetBefore = nvl(target.getOnHandQty());
            BigDecimal targetAfter = targetBefore.add(qty);
            target.setOnHandQty(targetAfter);
            target.setUnitCost(weightedUnitCost(targetBefore, nvl(target.getUnitCost()), qty, nvl(source.getUnitCost())));
            refreshAvailable(target);
            assertAvailableNonNegative(target, lineNo);
            touchBalance(target, DOC_QC_INSP_LOT, command.getInspNo(), command.getOperator());
            balanceMapper.updateById(target);
            InventoryTransaction inTx = newTransaction(keyBase + ":IN", BIZ_QC, DOC_QC_INSP_LOT,
                    command.getInspId(), command.getInspNo(), null, null, target,
                    DIR_IN, targetBefore, qty, targetAfter, nvl(target.getUnitCost()), command.getOperator());
            inTx.setRemark(disposalRemark);
            transactionMapper.insert(inTx);
            written++;
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseInbound(Long docId, String operator)
    {
        // 既有调用方（采购收货作废）语义逐字不变：固定按 PURCHASE_RECEIPT 定位原始入库流水
        return reverseInbound(DOC_PURCHASE_RECEIPT, docId, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseInbound(String docType, Long docId, String operator)
    {
        if (docId == null)
        {
            throw new ServiceException("冲销来源单据不能为空");
        }
        if (!StringUtils.hasText(docType) || !REVERSIBLE_INBOUND_DOC_TYPES.contains(docType))
        {
            // 白名单外一律拒绝：宁可报错也不猜类型，防止同 docId 跨单据冲错账（0161）
            throw new ServiceException("入库红冲仅支持单据类型["
                    + String.join("/", new TreeSet<>(REVERSIBLE_INBOUND_DOC_TYPES)) + "]，当前传入["
                    + text(docType) + "]");
        }
        List<InventoryTransaction> original = transactionMapper.selectList(
                new LambdaQueryWrapper<InventoryTransaction>()
                        .eq(InventoryTransaction::getDocType, docType)
                        .eq(InventoryTransaction::getDocId, docId)
                        .eq(InventoryTransaction::getDirection, DIR_IN)
                        .ne(InventoryTransaction::getBizType, BIZ_REVERSAL));
        if (original.isEmpty())
        {
            // 旧收货单未接入仓储信息时没有入库流水，作废时无库存可冲，直接放行；
            // 仓库入库单过账必有流水，返回 0 只可能是引擎幂等重放后的兜底路径
            return 0;
        }

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (InventoryTransaction source : original)
        {
            String idempotentKey = "REVERSE:" + source.getTxNo();
            if (existsTransaction(idempotentKey))
            {
                continue;
            }
            InventoryBalance balance = balanceMapper.selectByIdForUpdate(source.getBalanceId());
            if (balance == null)
            {
                throw new ServiceException("原入库结存行已不存在，无法冲销流水[" + source.getTxNo() + "]");
            }
            BigDecimal qty = nvl(source.getChangeQty());
            if (qty.signum() <= 0)
            {
                continue;
            }
            // 入库红冲只允许核销采购入库的正常落位行（AVAILABLE/IQC_PENDING）；
            // 其余状态说明该批已被质量搬运隔离，须走处置单据（0189）
            assertDisposalAllowed(balance, REVERSE_INBOUND_STATUSES, "入库红冲");
            if (effectiveAvailable(balance).compareTo(qty) < 0)
            {
                throw new ServiceException("结存不足无法冲销：物料[" + text(source.getMaterialCode())
                        + "]需冲销 " + plain(qty) + "，当前可选 " + plain(effectiveAvailable(balance))
                        + "（库存已被出库/预占/冻结占用）");
            }
            BigDecimal unitCost = nvl(source.getUnitCost());
            BigDecimal beforeQty = nvl(balance.getOnHandQty());
            BigDecimal afterQty = beforeQty.subtract(qty);
            Integer expectedVersion = balance.getVersion() == null ? 0 : balance.getVersion();
            balance.setOnHandQty(afterQty);
            balance.setUnitCost(rollbackWeightedUnitCost(beforeQty, nvl(balance.getUnitCost()), qty, unitCost));
            refreshAvailable(balance);
            touchBalance(balance, source.getDocType(), source.getDocNo(), operator);
            claimBalanceVersion(balance, expectedVersion);

            transactionMapper.insert(newTransaction(idempotentKey, BIZ_REVERSAL, source.getDocType(),
                    source.getDocId(), source.getDocNo(), source.getDocLineId(), source.getSourceDocNo(), balance,
                    DIR_OUT, beforeQty, qty, afterQty, unitCost, operator));
            balanceMapper.updateById(balance);
            outAmount = outAmount.add(lineAmount(qty, unitCost));
            qtyTotal = qtyTotal.add(qty);
            written++;
        }
        if (written > 0)
        {
            InventoryTransaction first = original.get(0);
            publishPosted(first.getDocType() + EVENT_REVERSE_SUFFIX, first.getDocId(), first.getDocNo(),
                    LocalDate.now(), operator, inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reverseOutbound(Long docId, String operator)
    {
        if (docId == null)
        {
            throw new ServiceException("冲销来源单据不能为空");
        }
        List<InventoryTransaction> original = transactionMapper.selectList(
                new LambdaQueryWrapper<InventoryTransaction>()
                        .eq(InventoryTransaction::getDocType, DOC_STOCK_ISSUE)
                        .eq(InventoryTransaction::getDocId, docId)
                        .eq(InventoryTransaction::getDirection, DIR_OUT)
                        .ne(InventoryTransaction::getBizType, BIZ_REVERSAL));
        if (original.isEmpty())
        {
            return 0;
        }

        int written = 0;
        BigDecimal inAmount = BigDecimal.ZERO;
        BigDecimal outAmount = BigDecimal.ZERO;
        BigDecimal qtyTotal = BigDecimal.ZERO;
        for (InventoryTransaction source : original)
        {
            String idempotentKey = "REVERSE_OUT:" + source.getTxNo();
            if (existsTransaction(idempotentKey))
            {
                continue;
            }
            InventoryBalance balance = balanceMapper.selectByIdForUpdate(source.getBalanceId());
            if (balance == null)
            {
                throw new ServiceException("原出库结存行已不存在，无法冲销流水[" + source.getTxNo() + "]");
            }
            BigDecimal qty = nvl(source.getChangeQty());
            if (qty.signum() <= 0)
            {
                continue;
            }
            // 出库红冲回补仅限出库通道合法状态的原行（AVAILABLE + 命令级白名单 HOLD）；
            // 冻结命中一律拒绝，防止红冲给被冻结批次凭空回补可用量（0189）
            assertDisposalAllowed(balance, REVERSE_OUTBOUND_STATUSES, "出库红冲");
            // 红字回补按原出库成本入账，移动加权后成本与出库前保持一致
            BigDecimal unitCost = nvl(source.getUnitCost());
            BigDecimal beforeQty = nvl(balance.getOnHandQty());
            BigDecimal afterQty = beforeQty.add(qty);
            Integer expectedVersion = balance.getVersion() == null ? 0 : balance.getVersion();
            balance.setOnHandQty(afterQty);
            balance.setUnitCost(weightedUnitCost(beforeQty, nvl(balance.getUnitCost()), qty, unitCost));
            refreshAvailable(balance);
            touchBalance(balance, source.getDocType(), source.getDocNo(), operator);
            claimBalanceVersion(balance, expectedVersion);

            transactionMapper.insert(newTransaction(idempotentKey, BIZ_REVERSAL, source.getDocType(),
                    source.getDocId(), source.getDocNo(), source.getDocLineId(), source.getSourceDocNo(), balance,
                    DIR_IN, beforeQty, qty, afterQty, unitCost, operator));
            balanceMapper.updateById(balance);
            inAmount = inAmount.add(lineAmount(qty, unitCost));
            qtyTotal = qtyTotal.add(qty);
            written++;
        }
        if (written > 0)
        {
            InventoryTransaction first = original.get(0);
            publishPosted(first.getDocType() + EVENT_REVERSE_SUFFIX, first.getDocId(), first.getDocNo(),
                    LocalDate.now(), operator, inAmount, outAmount, qtyTotal);
        }
        return written;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InventoryReservation reserve(ReserveCommand command)
    {
        if (command == null || command.getBalanceId() == null)
        {
            throw new ServiceException("预占库存余额不能为空");
        }
        if (!StringUtils.hasText(command.getSourceDocType()) || !StringUtils.hasText(command.getSourceDocNo()))
        {
            throw new ServiceException("预占来源单据类型与单据号不能为空");
        }
        if (command.getReservedQty() == null || command.getReservedQty().signum() <= 0)
        {
            throw new ServiceException("预占数量必须大于 0");
        }

        InventoryBalance balance = balanceMapper.selectByIdForUpdate(command.getBalanceId());
        if (balance == null)
        {
            throw new ServiceException("库存余额不存在或已删除");
        }
        if (!STATUS_AVAILABLE.equals(balance.getStockStatus()))
        {
            throw new ServiceException("仅可用(AVAILABLE)状态的库存可以预占");
        }
        freezeGuard.assertNotHeld(balance.getMaterialId(), balance.getMaterialCode(), balance.getLotNo(),
                balance.getWarehouseSiteId(), balance.getLocationSiteId());
        BigDecimal qty = scale6(command.getReservedQty());
        if (nvl(balance.getAvailableQty()).compareTo(qty) < 0)
        {
            throw new ServiceException("可用库存不足：物料[" + text(balance.getMaterialCode())
                    + "]可用 " + plain(balance.getAvailableQty()) + "，本次预占 " + plain(qty));
        }

        balance.setReservedQty(nvl(balance.getReservedQty()).add(qty));
        refreshAvailable(balance);
        touchBalance(balance, "STOCK_RESERVATION", command.getSourceDocNo(), command.getOperator());
        balanceMapper.updateById(balance);

        InventoryReservation reservation = new InventoryReservation();
        reservation.setReservationNo(businessCodeService.generate(RULE_RESERVATION));
        reservation.setSourceDocType(command.getSourceDocType());
        reservation.setSourceDocId(command.getSourceDocId());
        reservation.setSourceDocNo(command.getSourceDocNo());
        reservation.setSourceLineId(command.getSourceLineId());
        reservation.setBalanceId(balance.getId());
        reservation.setMaterialId(balance.getMaterialId());
        reservation.setMaterialCode(balance.getMaterialCode());
        reservation.setWarehouseSiteId(balance.getWarehouseSiteId());
        reservation.setZoneSiteId(balance.getZoneSiteId());
        reservation.setLocationSiteId(balance.getLocationSiteId());
        reservation.setLotNo(balance.getLotNo());
        reservation.setStockStatus(balance.getStockStatus());
        reservation.setReservedQty(qty);
        reservation.setFulfilledQty(BigDecimal.ZERO.setScale(6));
        reservation.setStatus(RES_ACTIVE);
        reservation.setRemark(command.getRemark());
        reservation.setCreateBy(command.getOperator());
        reservation.setUpdateBy(command.getOperator());
        reservationMapper.insert(reservation);
        return reservation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreReservation(Long reservationId, BigDecimal qty, String operator)
    {
        if (reservationId == null || qty == null || qty.signum() <= 0)
        {
            return;
        }
        InventoryReservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null)
        {
            throw new ServiceException("预占记录不存在或已删除");
        }
        InventoryBalance balance = balanceMapper.selectByIdForUpdate(reservation.getBalanceId());
        if (balance == null)
        {
            throw new ServiceException("预占关联的库存余额不存在或已删除");
        }

        // 退回已核销数量：预占额度重新锁定，余额 reserved_qty 同步回补，货回库后仍为该订单保留
        BigDecimal reserved = nvl(reservation.getReservedQty());
        BigDecimal fulfilled = nvl(reservation.getFulfilledQty()).subtract(scale6(qty)).max(BigDecimal.ZERO);
        reservation.setFulfilledQty(fulfilled);
        reservation.setStatus(fulfilled.signum() <= 0 ? RES_ACTIVE
                : (fulfilled.compareTo(reserved) >= 0 ? RES_FULFILLED : RES_PARTIAL));
        reservation.setUpdateBy(operator);
        reservationMapper.updateById(reservation);

        balance.setReservedQty(nvl(balance.getReservedQty()).add(scale6(qty)));
        refreshAvailable(balance);
        touchBalance(balance, "STOCK_RESERVATION", reservation.getReservationNo(), operator);
        balanceMapper.updateById(balance);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseReservation(Long reservationId, String operator)
    {
        if (reservationId == null)
        {
            throw new ServiceException("预占ID不能为空");
        }
        InventoryReservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null)
        {
            throw new ServiceException("预占记录不存在或已删除");
        }
        if (RES_RELEASED.equals(reservation.getStatus()))
        {
            throw new ServiceException("该预占已释放");
        }
        BigDecimal remaining = nvl(reservation.getReservedQty()).subtract(nvl(reservation.getFulfilledQty()));
        if (remaining.signum() <= 0)
        {
            throw new ServiceException("该预占已全部核销，无需释放");
        }

        InventoryBalance balance = balanceMapper.selectByIdForUpdate(reservation.getBalanceId());
        if (balance == null)
        {
            throw new ServiceException("预占关联的库存余额不存在或已删除");
        }
        balance.setReservedQty(nvl(balance.getReservedQty()).subtract(remaining).max(BigDecimal.ZERO));
        refreshAvailable(balance);
        touchBalance(balance, "STOCK_RESERVATION", reservation.getReservationNo(), operator);
        balanceMapper.updateById(balance);

        reservation.setStatus(RES_RELEASED);
        reservation.setUpdateBy(operator);
        reservationMapper.updateById(reservation);
    }

    @Override
    public BigDecimal sumAvailable(Long materialId, Long warehouseSiteId)
    {
        BigDecimal total = balanceMapper.sumAvailableByMaterial(materialId, warehouseSiteId);
        return total == null ? BigDecimal.ZERO : total;
    }

    private void validateCommand(InboundCommand command)
    {
        if (command == null || !StringUtils.hasText(command.getDocType()) || !StringUtils.hasText(command.getDocNo()))
        {
            throw new ServiceException("过账单据类型与单据号不能为空");
        }
        if (command.getWarehouseSiteId() == null)
        {
            throw new ServiceException("入库仓库不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            throw new ServiceException("入库明细不能为空");
        }
        for (int i = 0; i < command.getLines().size(); i++)
        {
            InboundLine line = command.getLines().get(i);
            if (line == null || line.getMaterialId() == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不能为空", i + 1));
            }
            if (line.getLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行目标库位不能为空", i + 1));
            }
            if (line.getZoneSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行目标库区不能为空", i + 1));
            }
        }
    }

    private void validateOutbound(OutboundCommand command)
    {
        if (command == null || !StringUtils.hasText(command.getDocType()) || !StringUtils.hasText(command.getDocNo()))
        {
            throw new ServiceException("过账单据类型与单据号不能为空");
        }
        if (command.getWarehouseSiteId() == null)
        {
            throw new ServiceException("出库仓库不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            throw new ServiceException("出库明细不能为空");
        }
        for (int i = 0; i < command.getLines().size(); i++)
        {
            OutboundLine line = command.getLines().get(i);
            if (line == null || line.getMaterialId() == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不能为空", i + 1));
            }
            if (line.getZoneSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行出库库区不能为空", i + 1));
            }
            if (line.getLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行出库库位不能为空", i + 1));
            }
        }
    }

    private void validateTransfer(TransferCommand command)
    {
        if (command == null || !StringUtils.hasText(command.getDocNo()))
        {
            throw new ServiceException("调拨单号不能为空");
        }
        if (command.getFromWarehouseSiteId() == null || command.getToWarehouseSiteId() == null)
        {
            throw new ServiceException("调出仓库与调入仓库不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            throw new ServiceException("调拨明细不能为空");
        }
        for (int i = 0; i < command.getLines().size(); i++)
        {
            TransferLine line = command.getLines().get(i);
            if (line == null || line.getMaterialId() == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不能为空", i + 1));
            }
            if (line.getFromZoneSiteId() == null || line.getFromLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调出库区/库位不能为空", i + 1));
            }
            if (line.getToZoneSiteId() == null || line.getToLocationSiteId() == null)
            {
                throw new ServiceException(String.format("第 %d 行调入库区/库位不能为空", i + 1));
            }
        }
    }

    private void validateCountAdjust(CountAdjustCommand command)
    {
        if (command == null || !StringUtils.hasText(command.getDocNo()))
        {
            throw new ServiceException("盘点单号不能为空");
        }
        if (command.getWarehouseSiteId() == null)
        {
            throw new ServiceException("盘点仓库不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            throw new ServiceException("盘点明细不能为空");
        }
        for (int i = 0; i < command.getLines().size(); i++)
        {
            CountAdjustLine line = command.getLines().get(i);
            if (line == null || line.getBalanceId() == null || line.getBookQty() == null)
            {
                throw new ServiceException(String.format("第 %d 行账面余额与账面数量不能为空", i + 1));
            }
        }
    }

    private void validateQcTransition(QcTransitionCommand command)
    {
        if (command == null || !StringUtils.hasText(command.getInspNo()))
        {
            throw new ServiceException("QC 过账检验单号不能为空");
        }
        if (!StringUtils.hasText(command.getEventKey()))
        {
            throw new ServiceException("QC 过账动作标识不能为空");
        }
        if (command.getLines() == null || command.getLines().isEmpty())
        {
            throw new ServiceException("QC 状态转换明细不能为空");
        }
        for (int i = 0; i < command.getLines().size(); i++)
        {
            QcTransitionLine line = command.getLines().get(i);
            if (line == null || line.getSourceBalanceId() == null)
            {
                throw new ServiceException(String.format("第 %d 行来源库存余额不能为空", i + 1));
            }
            if (!StringUtils.hasText(line.getFromStatus()) || !StringUtils.hasText(line.getToStatus()))
            {
                throw new ServiceException(String.format("第 %d 行转出/转入状态不能为空", i + 1));
            }
            String from = line.getFromStatus();
            String to = line.getToStatus();
            if (!QC_STATUS_TRANSITIONS.containsKey(from) || !QC_STATUS_TRANSITIONS.containsKey(to))
            {
                throw new ServiceException(String.format("第 %d 行库存状态取值非法：转出[%s]、转入[%s]，仅允许[%s]",
                        i + 1, from, to, String.join("/", new TreeSet<>(QC_STATUS_TRANSITIONS.keySet()))));
            }
            if (STATUS_REJECTED.equals(from) && STATUS_AVAILABLE.equals(to))
            {
                // 不走通用矩阵文案：这条边被拒是设计决定，必须给可执行的下一步
                throw new ServiceException(String.format(
                        "第 %d 行拒绝 REJECTED→AVAILABLE：不合格转可用必须以让步接收（特采）单据为依据，"
                        + "本通道不承载特采判定，请通过让步接收单据流程处理后再搬运库存", i + 1));
            }
            Set<String> targets = QC_STATUS_TRANSITIONS.get(from);
            if (!targets.contains(to))
            {
                throw new ServiceException(String.format("第 %d 行状态转换 %s→%s 不在合法矩阵内，%s 仅允许转入[%s]",
                        i + 1, from, to, from,
                        targets.isEmpty() ? "无（终态不可搬出）" : String.join("/", new TreeSet<>(targets))));
            }
        }
    }

    private boolean existsTransaction(String idempotentKey)
    {
        Long count = transactionMapper.selectCount(new LambdaQueryWrapper<InventoryTransaction>()
                .eq(InventoryTransaction::getIdempotentKey, idempotentKey));
        return count != null && count > 0;
    }

    /**
     * QC 搬运幂等键前缀：单号 + 动作标识 + 行号 + 目标状态（OUT/IN 腿各自加后缀）。
     */
    private String qcKeyBase(QcTransitionCommand command, QcTransitionLine line, int lineNo)
    {
        return KEY_QC_INSP + ":" + command.getInspNo() + ":" + command.getEventKey()
                + ":" + lineNo + ":" + line.getToStatus();
    }

    /**
     * 冻结一致性校验（BORY-12-0190）：搬运命令中所有「未落账且从 HOLD 搬出」的行数量合计，
     * 必须先通过 {@link InventoryFreezeGuard#assertHoldReleaseAuthorized} 的事件背书与
     * 核准释放量口径，才允许进入搬运写路径。已落账行按幂等键剔除，保证重试/重放不重复计数。
     * HOLD→AVAILABLE 与 HOLD→IQC_PENDING 同为解除质量隔离，统一要求放行依据；
     * 搬入 HOLD（冻结联动）与收紧方向（REJECTED/SCRAP）不受此闸约束。
     */
    private void assertHoldReleaseConsistent(QcTransitionCommand command)
    {
        BigDecimal pendingRelease = BigDecimal.ZERO;
        for (QcTransitionLine line : command.getLines())
        {
            if (line == null || line.getQty() == null || line.getQty().signum() <= 0
                    || !STATUS_HOLD.equals(line.getFromStatus()))
            {
                continue;
            }
            int lineNo = line.getLineNo() == null ? 0 : line.getLineNo();
            if (existsTransaction(qcKeyBase(command, line, lineNo) + ":OUT"))
            {
                continue;
            }
            pendingRelease = pendingRelease.add(scale6(line.getQty()));
        }
        if (pendingRelease.signum() > 0)
        {
            freezeGuard.assertHoldReleaseAuthorized(command.getInspId(), command.getInspNo(),
                    command.getEventKey(), pendingRelease);
        }
    }

    /**
     * 处置留痕文案：状态对 + 行上原始备注（如「质量冻结事件同步：xx」「NCR 处置说明」），
     * 截断到 480 字符以适配流水 remark 列宽。
     */
    private String qcDisposalRemark(QcTransitionLine line)
    {
        String remark = "QC 状态搬运 " + line.getFromStatus() + "→" + line.getToStatus()
                + (StringUtils.hasText(line.getRemark()) ? "；" + line.getRemark() : "");
        return remark.length() > 480 ? remark.substring(0, 480) : remark;
    }

    /**
     * 批次按 (material_id, lot_no) 复用；无批次物料返回 0。
     * 并发首建撞唯一键时回查已存在行。
     */
    private long ensureLot(String docType, String docNo, String operator, Long materialId, String materialCode,
                           String lotNo, Long supplierId, String supplierLotNo,
                           LocalDate productionDate, LocalDate expiryDate)
    {
        if (!StringUtils.hasText(lotNo))
        {
            return 0L;
        }
        InventoryLot existing = lotMapper.selectOne(new LambdaQueryWrapper<InventoryLot>()
                .eq(InventoryLot::getMaterialId, materialId)
                .eq(InventoryLot::getLotNo, lotNo));
        if (existing != null)
        {
            return existing.getId();
        }
        InventoryLot lot = new InventoryLot();
        lot.setLotNo(lotNo);
        lot.setMaterialId(materialId);
        lot.setMaterialCode(materialCode);
        lot.setSupplierId(supplierId);
        lot.setSupplierLotNo(supplierLotNo);
        lot.setProductionDate(productionDate);
        lot.setExpiryDate(expiryDate);
        lot.setSourceDocType(docType);
        lot.setSourceDocNo(docNo);
        lot.setStatus(LOT_NORMAL);
        lot.setCreateBy(operator);
        lot.setUpdateBy(operator);
        try
        {
            lotMapper.insert(lot);
            return lot.getId();
        }
        catch (DuplicateKeyException e)
        {
            InventoryLot concurrent = lotMapper.selectOne(new LambdaQueryWrapper<InventoryLot>()
                    .eq(InventoryLot::getMaterialId, materialId)
                    .eq(InventoryLot::getLotNo, lotNo));
            if (concurrent == null)
            {
                throw e;
            }
            return concurrent.getId();
        }
    }

    /**
     * 六维余额：先按行锁取，取不到则新建；并发首建撞唯一键时重新加锁取回。
     */
    private InventoryBalance lockOrCreateBalance(String docType, String docNo, String operator,
                                                 Site warehouse, Site zone, Site location,
                                                 Long materialId, String materialCode, String materialName,
                                                 String specModel, Long baseUnitId, String baseUom,
                                                 long lotId, String lotNo, String stockStatus)
    {
        InventoryBalance balance = balanceMapper.selectForUpdate(materialId, warehouse.getId(),
                zone.getId(), location.getId(), lotNo, stockStatus);
        if (balance != null)
        {
            return balance;
        }

        InventoryBalance created = new InventoryBalance();
        created.setMaterialId(materialId);
        created.setMaterialCode(materialCode);
        created.setMaterialName(materialName);
        created.setSpecModel(specModel);
        created.setBaseUnitId(baseUnitId);
        created.setBaseUom(baseUom);
        created.setWarehouseSiteId(warehouse.getId());
        created.setWarehouseName(warehouse.getSiteName());
        created.setZoneSiteId(zone.getId());
        created.setZoneName(zone.getSiteName());
        created.setLocationSiteId(location.getId());
        created.setLocationCode(location.getSiteCode());
        created.setLocationName(location.getSiteName());
        created.setLotId(lotId);
        created.setLotNo(lotNo);
        created.setStockStatus(stockStatus);
        created.setOnHandQty(BigDecimal.ZERO.setScale(6));
        created.setReservedQty(BigDecimal.ZERO.setScale(6));
        created.setFrozenQty(BigDecimal.ZERO.setScale(6));
        created.setAvailableQty(BigDecimal.ZERO.setScale(6));
        created.setUnitCost(BigDecimal.ZERO.setScale(6));
        created.setLastSourceType(docType);
        created.setLastSourceNo(docNo);
        created.setVersion(0);
        created.setCreateBy(operator);
        created.setUpdateBy(operator);
        try
        {
            balanceMapper.insert(created);
            return created;
        }
        catch (DuplicateKeyException e)
        {
            InventoryBalance concurrent = balanceMapper.selectForUpdate(materialId, warehouse.getId(),
                    zone.getId(), location.getId(), lotNo, stockStatus);
            if (concurrent == null)
            {
                throw e;
            }
            return concurrent;
        }
    }

    /**
     * QC 状态转换的目标余额：按源行六维 + 目标状态加锁，不存在则复制源行维度新建。
     * toStatus 已在 {@code validateQcTransition} 过取值枚举 + 搬运矩阵，这里不会落非法状态行。
     */
    private InventoryBalance lockOrCreateTransitionBalance(InventoryBalance source, String toStatus,
                                                           String docNo, String operator)
    {
        InventoryBalance target = balanceMapper.selectForUpdate(source.getMaterialId(), source.getWarehouseSiteId(),
                source.getZoneSiteId(), source.getLocationSiteId(), source.getLotNo(), toStatus);
        if (target != null)
        {
            return target;
        }

        InventoryBalance created = new InventoryBalance();
        created.setMaterialId(source.getMaterialId());
        created.setMaterialCode(source.getMaterialCode());
        created.setMaterialName(source.getMaterialName());
        created.setSpecModel(source.getSpecModel());
        created.setBaseUnitId(source.getBaseUnitId());
        created.setBaseUom(source.getBaseUom());
        created.setWarehouseSiteId(source.getWarehouseSiteId());
        created.setWarehouseName(source.getWarehouseName());
        created.setZoneSiteId(source.getZoneSiteId());
        created.setZoneName(source.getZoneName());
        created.setLocationSiteId(source.getLocationSiteId());
        created.setLocationCode(source.getLocationCode());
        created.setLocationName(source.getLocationName());
        created.setLotId(source.getLotId());
        created.setLotNo(source.getLotNo());
        created.setStockStatus(toStatus);
        created.setOnHandQty(BigDecimal.ZERO.setScale(6));
        created.setReservedQty(BigDecimal.ZERO.setScale(6));
        created.setFrozenQty(BigDecimal.ZERO.setScale(6));
        created.setAvailableQty(BigDecimal.ZERO.setScale(6));
        created.setUnitCost(nvl(source.getUnitCost()));
        created.setLastSourceType(DOC_QC_INSP_LOT);
        created.setLastSourceNo(docNo);
        created.setVersion(0);
        created.setCreateBy(operator);
        created.setUpdateBy(operator);
        try
        {
            balanceMapper.insert(created);
            return created;
        }
        catch (DuplicateKeyException e)
        {
            InventoryBalance concurrent = balanceMapper.selectForUpdate(source.getMaterialId(),
                    source.getWarehouseSiteId(), source.getZoneSiteId(), source.getLocationSiteId(),
                    source.getLotNo(), toStatus);
            if (concurrent == null)
            {
                throw e;
            }
            return concurrent;
        }
    }

    /**
     * 核销预占：锁预占行，累加 fulfilled_qty 并按余量切换 PARTIAL/FULFILLED。
     *
     * @return 本次应从余额 reserved_qty 中冲减的数量
     */
    private BigDecimal settleReservation(Long reservationId, InventoryBalance balance, BigDecimal qty, String operator)
    {
        InventoryReservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null)
        {
            throw new ServiceException("关联的库存预占不存在或已删除");
        }
        if (!RES_ACTIVE.equals(reservation.getStatus()) && !RES_PARTIAL.equals(reservation.getStatus()))
        {
            throw new ServiceException("预占状态[" + reservation.getStatus() + "]不允许核销");
        }
        if (!Objects.equals(reservation.getBalanceId(), balance.getId()))
        {
            throw new ServiceException("预占关联的库存余额与出库库位/批次不一致");
        }
        BigDecimal reserved = nvl(reservation.getReservedQty());
        BigDecimal fulfilled = nvl(reservation.getFulfilledQty());
        BigDecimal remaining = reserved.subtract(fulfilled);
        if (remaining.compareTo(qty) < 0)
        {
            throw new ServiceException("核销数量[" + plain(qty) + "]超过预占余量[" + plain(remaining) + "]");
        }
        BigDecimal newFulfilled = fulfilled.add(qty);
        reservation.setFulfilledQty(newFulfilled);
        reservation.setStatus(newFulfilled.compareTo(reserved) >= 0 ? RES_FULFILLED : RES_PARTIAL);
        reservation.setUpdateBy(operator);
        reservationMapper.updateById(reservation);
        return qty;
    }

    /**
     * 过账行金额口径：与流水 change_amount 完全同式（数量 × 单价，HALF_UP 保留 2 位）。
     */
    private BigDecimal lineAmount(BigDecimal qty, BigDecimal unitCost)
    {
        return qty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 业务日期缺失时以当天兜底（冲销等无入参日期的入口由调用方直接传当天）。
     */
    private LocalDate bizDateOrToday(LocalDate bizDate)
    {
        return bizDate == null ? LocalDate.now() : bizDate;
    }

    /**
     * 过账成功后同事务同步发布事件；只在 written &gt; 0 时调用，幂等重放全部跳过时不发布。
     * variables 固定四键：amount = inAmount - outAmount、inAmount、outAmount（2 位）、qty（6 位）。
     */
    private void publishPosted(String sourceType, Long sourceId, String sourceNo, LocalDate bizDate,
                               String operator, BigDecimal inAmount, BigDecimal outAmount, BigDecimal qtyTotal)
    {
        Map<String, BigDecimal> variables = new LinkedHashMap<>();
        variables.put("amount", inAmount.subtract(outAmount).setScale(2, RoundingMode.HALF_UP));
        variables.put("inAmount", inAmount.setScale(2, RoundingMode.HALF_UP));
        variables.put("outAmount", outAmount.setScale(2, RoundingMode.HALF_UP));
        variables.put("qty", qtyTotal.setScale(6, RoundingMode.HALF_UP));
        eventPublisher.publishEvent(new BusinessDocumentPostedEvent(EVENT_SOURCE_SYSTEM, sourceType, sourceId,
                sourceNo, bizDate, null, operator, variables));
    }

    private InventoryTransaction newTransaction(String idempotentKey, String bizType, String docType, Long docId,
                                                String docNo, Long docLineId, String sourceDocNo,
                                                InventoryBalance balance, String direction,
                                                BigDecimal beforeQty, BigDecimal changeQty, BigDecimal afterQty,
                                                BigDecimal unitCost, String operator)
    {
        InventoryTransaction tx = new InventoryTransaction();
        tx.setTxNo("TX" + IdWorker.getId());
        tx.setIdempotentKey(idempotentKey);
        tx.setBizType(bizType);
        tx.setDocType(docType);
        tx.setDocId(docId);
        tx.setDocNo(docNo);
        tx.setDocLineId(docLineId);
        tx.setSourceDocNo(sourceDocNo);
        tx.setBalanceId(balance.getId());
        tx.setMaterialId(balance.getMaterialId());
        tx.setMaterialCode(balance.getMaterialCode());
        tx.setWarehouseSiteId(balance.getWarehouseSiteId());
        tx.setZoneSiteId(balance.getZoneSiteId());
        tx.setLocationSiteId(balance.getLocationSiteId());
        tx.setLotNo(balance.getLotNo());
        tx.setStockStatus(balance.getStockStatus());
        tx.setDirection(direction);
        tx.setBeforeQty(beforeQty);
        tx.setChangeQty(changeQty);
        tx.setAfterQty(afterQty);
        tx.setBaseUom(balance.getBaseUom());
        tx.setUnitCost(unitCost);
        tx.setChangeAmount(changeQty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP));
        tx.setOperator(operator);
        tx.setTxTime(LocalDateTime.now());
        tx.setCreateBy(operator);
        tx.setUpdateBy(operator);
        return tx;
    }

    /**
     * 入库成本：行上携带有效成本时以行成本入账，否则沿用余额现有成本（不允许把成本冲成 0）。
     */
    private BigDecimal resolveInboundCost(InventoryBalance balance, BigDecimal lineCost)
    {
        if (lineCost != null && lineCost.signum() > 0)
        {
            return scale6(lineCost);
        }
        return nvl(balance.getUnitCost());
    }

    /**
     * 移动加权成本：(旧量×旧价 + 入量×入价) ÷ (旧量+入量)；旧量为 0 时直接取入价。
     */
    private BigDecimal weightedUnitCost(BigDecimal oldQty, BigDecimal oldCost, BigDecimal addQty, BigDecimal addCost)
    {
        BigDecimal baseQty = nvl(oldQty);
        BigDecimal inQty = nvl(addQty);
        BigDecimal inCost = nvl(addCost);
        BigDecimal totalQty = baseQty.add(inQty);
        if (baseQty.signum() <= 0 || totalQty.signum() <= 0)
        {
            return inCost.setScale(6, RoundingMode.HALF_UP);
        }
        return baseQty.multiply(nvl(oldCost)).add(inQty.multiply(inCost))
                .divide(totalQty, 6, RoundingMode.HALF_UP);
    }

    /**
     * 入库红冲按原入库单价从余额移动加权成本中扣回：
     * 剩余成本 = (冲前数量×冲前单价 - 冲销数量×原入库单价) ÷ 剩余数量；
     * 全部冲完或成本扣回为负时归零，避免剩余余额挂账或出现负成本。
     */
    private BigDecimal rollbackWeightedUnitCost(BigDecimal beforeQty, BigDecimal currentCost,
            BigDecimal removeQty, BigDecimal removeCost)
    {
        BigDecimal before = nvl(beforeQty);
        BigDecimal remainingQty = before.subtract(nvl(removeQty));
        if (remainingQty.signum() <= 0)
        {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal remainingValue = before.multiply(nvl(currentCost))
                .subtract(nvl(removeQty).multiply(nvl(removeCost)));
        if (remainingValue.signum() <= 0)
        {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return remainingValue.divide(remainingQty, 6, RoundingMode.HALF_UP);
    }

    /**
     * 仅 AVAILABLE 状态行维护可用量 = 在库 - 预留 - 冻结；其余状态在库即全额可用。
     * 非 AVAILABLE 行的核销/红冲口径必须先过 {@link #assertDisposalAllowed}
     * （BORY-12-0189）：这里返回在库量只是白名单放行行（如入库红冲的 IQC_PENDING）的上限口径。
     */
    private BigDecimal effectiveAvailable(InventoryBalance balance)
    {
        if (STATUS_AVAILABLE.equals(balance.getStockStatus()))
        {
            return nvl(balance.getAvailableQty());
        }
        return nvl(balance.getOnHandQty());
    }

    /**
     * 断言式守卫（BORY-12-0191）：搬运落库后任何状态行的 available_qty 都不允许为负。
     * 为负说明该行的预占/冻结台账与在库量已经脱钩，此时继续记账会把失真扩散到流水，
     * 直接抛错回滚整单，转人工核对 inv_balance。
     */
    private void assertAvailableNonNegative(InventoryBalance balance, int lineNo)
    {
        BigDecimal available = balance.getAvailableQty();
        if (available != null && available.signum() < 0)
        {
            throw new ServiceException("QC 过账可用量将为负：第 " + lineNo + " 行物料["
                    + text(balance.getMaterialCode()) + "]状态[" + text(balance.getStockStatus())
                    + "]可用 " + plain(available) + "，预占/冻结台账与在库量不一致，请人工核对库存余额后重试");
        }
    }

    /**
     * 核销/红冲通道共用守卫（BORY-12-0189，与 QC 搬运矩阵同源）：先查活动冻结单拦截，
     * 再要求余额行状态在本入口命令级白名单内。HOLD/REJECTED/SCRAP 等隔离状态只能由
     * 专用处置单据（QC 状态搬运、NCR 处置）消化——否则一次盘亏或红冲就能把质量隔离
     * 库存无审批核销干净，冻结与处置审批双双失效。
     */
    private void assertDisposalAllowed(InventoryBalance balance, Set<String> allowedStatuses, String action)
    {
        freezeGuard.assertNotHeld(balance.getMaterialId(), balance.getMaterialCode(), balance.getLotNo(),
                balance.getWarehouseSiteId(), balance.getLocationSiteId(), action);
        String status = balance.getStockStatus();
        if (!allowedStatuses.contains(status))
        {
            throw new ServiceException("物料[" + text(balance.getMaterialCode()) + "]批次["
                    + text(balance.getLotNo()) + "]库存状态[" + text(status) + "]不允许" + action
                    + "，仅允许[" + String.join("/", new TreeSet<>(allowedStatuses)) + "]"
                    + "；隔离状态库存请经专用处置单据（QC 状态搬运/NCR 处置）消化");
        }
    }

    private void refreshAvailable(InventoryBalance balance)
    {
        if (STATUS_AVAILABLE.equals(balance.getStockStatus()))
        {
            balance.setAvailableQty(nvl(balance.getOnHandQty())
                    .subtract(nvl(balance.getReservedQty()))
                    .subtract(nvl(balance.getFrozenQty())));
        }
    }

    private void touchBalance(InventoryBalance balance, String docType, String docNo, String operator)
    {
        balance.setLastSourceType(docType);
        balance.setLastSourceNo(docNo);
        balance.setUpdateBy(operator);
        balance.setVersion(balance.getVersion() == null ? 1 : balance.getVersion() + 1);
    }

    /**
     * 红冲写台账前的版本抢占：UPDATE ... WHERE version = ? 必须命中 1 行，否则事务中止。
     */
    private void claimBalanceVersion(InventoryBalance balance, Integer expectedVersion)
    {
        int claimed = balanceMapper.claimBalanceVersion(balance.getId(), expectedVersion);
        if (claimed != 1)
        {
            throw new OptimisticLockingFailureException("库存余额版本冲突，无法抢占红冲：balanceId="
                    + balance.getId() + "，expectedVersion=" + expectedVersion);
        }
    }

    private Site requireEnabledSite(Long siteId, String label)
    {
        Site site = siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException(label + "[" + site.getSiteName() + "]已停用");
        }
        return site;
    }

    /**
     * 子节点必须存在、启用，且位于父节点子树内（node_path 前缀判定）。
     */
    private Site requireChildSite(Map<Long, Site> cache, Long siteId, Site parent, String label)
    {
        Site site = cache.get(siteId);
        if (site == null)
        {
            site = requireEnabledSite(siteId, label);
            cache.put(siteId, site);
        }
        String parentPath = parent.getNodePath();
        String childPath = site.getNodePath();
        if (parentPath == null || childPath == null || !childPath.startsWith(parentPath))
        {
            throw new ServiceException(label + "[" + site.getSiteName() + "]不在上级地点["
                    + parent.getSiteName() + "]下，请检查地点树层级");
        }
        return site;
    }

    private String sizeError(String action, int lineNo, String materialCode, String lotNo)
    {
        return action + "库存不足：第 " + lineNo + " 行物料[" + text(materialCode) + "]"
                + (StringUtils.hasText(lotNo) ? "批次[" + lotNo + "]" : "") + "在指定库位无结存";
    }

    private String normalizeLotNo(String lotNo)
    {
        return StringUtils.hasText(lotNo) ? lotNo.trim() : "";
    }

    private String statusOrDefault(String stockStatus)
    {
        return StringUtils.hasText(stockStatus) ? stockStatus : STATUS_AVAILABLE;
    }

    /**
     * 出库/调拨默认仅允许可用(AVAILABLE)状态记账；专用业务可经
     * {@link OutboundCommand#getAllowedStockStatuses()} 显式追加允许状态（如委外不良退修 HOLD 出库）。
     * HOLD/REJECTED/SCRAP 等状态的处置必须走专用单据与审批，状态间搬运仅允许
     * 内部 {@link #postQcStatusTransition} 转换；该通道自身与本法同级受控（BORY-12-0190）：
     * 合法配对矩阵 + 状态取值枚举 + 搬出 HOLD 的冻结一致性校验（QUALITY_RELEASE 事件背书，
     * 不超冻结单核准释放量），不存在绕过矩阵把隔离量洗回 AVAILABLE 的路径。
     */
    private void requireIssuableStatus(String stockStatus, Set<String> allowedStatuses, String action,
            int lineNo, String materialCode)
    {
        Set<String> allowed = allowedStatuses == null || allowedStatuses.isEmpty()
                ? Set.of(STATUS_AVAILABLE) : new TreeSet<>(allowedStatuses);
        if (!allowed.contains(stockStatus))
        {
            throw new ServiceException(String.format("%s第 %d 行物料[%s]库存状态[%s]不允许%s，仅允许[%s]状态可%s",
                    action, lineNo, text(materialCode), stockStatus, action, String.join("/", allowed), action));
        }
    }

    private String text(String value)
    {
        return StringUtils.hasText(value) ? value : "-";
    }

    private String plain(BigDecimal value)
    {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private BigDecimal scale6(BigDecimal value)
    {
        return value.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO.setScale(6) : value;
    }
}
