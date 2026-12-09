package com.bory.outsource.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsMaterialIssue;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.OsOrderOperation;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.OsReconcileStatement;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.domain.dto.OutsideStockCommand;
import com.bory.outsource.domain.support.OutsideCostCalculator;
import com.bory.outsource.domain.support.OutsourceQtyCalculator;
import com.bory.outsource.domain.vo.OutsourceQtySplit;
import com.bory.outsource.mapper.OsAlertLogMapper;
import com.bory.outsource.mapper.OsCostRecordMapper;
import com.bory.outsource.mapper.OsMaterialIssueMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.mapper.OsOrderOperationMapper;
import com.bory.outsource.mapper.OsQcRecordMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.mapper.OsReconcileStatementMapper;
import com.bory.outsource.service.IOutsourceOrderService;
import com.bory.outsource.service.OutsideStockDomainService;
import com.bory.outsource.service.SubcontractPassProcessor;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 委外统一放行处理器实现。
 * <p>同一事务内依次完成：库存状态转换 → 客供用料倒冲 → 行/工序进度 → 模具模次与寿命预警
 * → 加工费/材料扣款 → 质检记录收尾 → 订单状态刷新。任一环节失败整单回滚，
 * 保证「需检判定」与「免检自动放行」两条路径数据口径完全一致。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class SubcontractPassProcessorImpl implements SubcontractPassProcessor
{
    private static final String QC_RESULT_PENDING = "PENDING";

    private static final String QC_RESULT_NOT_REQUIRED = "NOT_REQUIRED";

    private static final String QC_RESULT_PASSED = "PASSED";

    private static final String QC_RESULT_PARTIAL = "PARTIAL";

    private static final String DUTY_COMPANY = "COMPANY";

    private static final String DUTY_SUPPLIER = "SUPPLIER";

    private static final String STOCK_IQC_PENDING = "IQC_PENDING";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String STOCK_HOLD = "HOLD";

    private static final String STOCK_SCRAP = "SCRAP";

    private static final String EVENT_RELEASE = "RELEASE";

    private static final String TXN_BACKFLUSH_OUT = "BACKFLUSH_OUT";

    private static final String BIZ_QC = "QC";

    private static final String ISSUE_CONFIRMED = "CONFIRMED";

    private static final String BACKFLUSH_DONE = "DONE";

    private static final String FEE_PROCESSING = "PROCESSING_FEE";

    private static final String FEE_MATERIAL_DEDUCT = "MATERIAL_DEDUCT";

    private static final String RECONCILE_UNRECONCILED = "UNRECONCILED";

    private static final String DOC_CONFIRMED = "CONFIRMED";

    private static final String DOC_INVOICED = "INVOICED";

    private static final String DOC_PARTIAL_PAID = "PARTIAL_PAID";

    private static final String DOC_PAID = "PAID";

    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final String MOLD_OWNER_COMPANY = "COMPANY";

    private static final String ALERT_MOLD_LIFE = "MOLD_LIFE";

    private static final String ALERT_LEVEL_ERROR = "ERROR";

    private static final String ALERT_UNHANDLED = "UNHANDLED";

    private static final String RULE_COST = "OUTSOURCE_COST";

    private static final String RULE_ALERT = "OUTSOURCE_ALERT";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final BigDecimal ONE = BigDecimal.ONE;

    @Autowired
    private OsQcRecordMapper qcRecordMapper;

    @Autowired
    private OsReceiptMapper receiptMapper;

    @Autowired
    private OsReceiptDetailMapper receiptDetailMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private OsOrderDetailMapper orderDetailMapper;

    @Autowired
    private OsOrderOperationMapper orderOperationMapper;

    @Autowired
    private OsOrderMaterialMapper orderMaterialMapper;

    @Autowired
    private OsOrderMoldMapper moldMapper;

    @Autowired
    private OsAlertLogMapper alertLogMapper;

    @Autowired
    private OsCostRecordMapper costRecordMapper;

    @Autowired
    private OsReconcileStatementMapper statementMapper;

    @Autowired
    private OsMaterialIssueMapper issueMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private IInventoryPostingService inventoryPostingService;

    @Autowired
    private OutsideStockDomainService outsideStockService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IOutsourceOrderService orderService;

    @Override
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void release(OsQcRecord record, OsQcJudgeDTO dto, String operator)
    {
        if (record == null)
        {
            throw new ServiceException("OS_QC_NOT_FOUND: 质检记录不存在");
        }
        if (dto == null)
        {
            throw new ServiceException("OS_QC_JUDGE_REQUIRED: 质检判定参数不能为空");
        }
        if (record.getInspectTime() != null || QC_RESULT_PASSED.equals(record.getQcResult())
                || QC_RESULT_PARTIAL.equals(record.getQcResult()))
        {
            throw new ServiceException("OS_QC_ALREADY_JUDGED: 该质检记录已判定，不允许重复提交");
        }
        if (!QC_RESULT_PENDING.equals(record.getQcResult()) && !QC_RESULT_NOT_REQUIRED.equals(record.getQcResult()))
        {
            throw new ServiceException("OS_QC_STATUS_INVALID: 仅待检或免检记录允许放行");
        }
        // 先锁订单再写子表：与收货确认的加锁顺序（订单 → 明细）一致，避免 ABBA 死锁；
        // 同一订单的多张质检记录判定被串行化，防止明细/用料/模次读改写丢失更新
        lockOrder(record.getOrderId());
        OutsourceQtySplit split = OutsourceQtyCalculator.split(record.getInspectionQty(),
                dto.getQualifiedQty(), dto.getRejectedQty(), dto.getDisposeMethod());
        if (dto.getScrapQty() != null && dto.getScrapQty().compareTo(split.getScrapQty()) != 0)
        {
            throw new ServiceException("OS_QC_SCRAP_MISMATCH: 入参报废量 " + dto.getScrapQty().toPlainString()
                    + " 与处置方式派生的报废量 " + split.getScrapQty().toPlainString() + " 不一致");
        }
        String dutyParty = resolveDutyParty(dto.getDutyParty());
        OsReceipt receipt = receiptMapper.selectById(record.getReceiptId());
        if (receipt == null)
        {
            throw new ServiceException("OS_QC_RECEIPT_NOT_FOUND: 质检记录关联的收货单不存在");
        }
        OsReceiptDetail receiptDetail = receiptDetailMapper.selectById(record.getReceiptDetailId());
        if (receiptDetail == null)
        {
            throw new ServiceException("OS_QC_RECEIPT_DETAIL_NOT_FOUND: 质检记录关联的收货明细不存在");
        }
        OsOrderDetail orderDetail = orderDetailMapper.selectById(record.getOrderDetailId());
        if (orderDetail == null)
        {
            throw new ServiceException("OS_QC_ORDER_DETAIL_NOT_FOUND: 质检记录关联的订单明细不存在");
        }

        if (!QC_RESULT_NOT_REQUIRED.equals(record.getQcResult()))
        {
            applyStockTransition(record, receipt, receiptDetail, split, operator);
        }
        BigDecimal scrapMaterialCost = applyBackflush(record, receipt, split, operator);
        applyProgress(receiptDetail, orderDetail, split, dto, operator);
        applyMolds(record, receipt, split, operator);
        applyCosts(record, receipt, orderDetail, split, scrapMaterialCost, dutyParty, operator);
        finalizeRecord(record, dto, split, dutyParty, operator);
        orderService.refreshOrderStatus(record.getOrderId(), operator);
    }

    /**
     * 第 1 步：待检余额按 有效/冻结/报废 三路转换，来源与数量来自本次检验批。
     */
    private void applyStockTransition(OsQcRecord record, OsReceipt receipt, OsReceiptDetail receiptDetail,
            OutsourceQtySplit split, String operator)
    {
        InventoryBalance source = findPendingBalance(receipt, receiptDetail);
        if (source == null)
        {
            throw new ServiceException("OS_QC_BALANCE_NOT_FOUND: 第 " + receiptDetail.getLineNo()
                    + " 行物料[" + receiptDetail.getMaterialCode() + "]未找到待检余额行");
        }
        List<QcTransitionLine> lines = new ArrayList<>();
        int lineNo = 0;
        if (split.getEffectiveStockQty().signum() > 0)
        {
            lines.add(transitionLine(++lineNo, source.getId(), STOCK_AVAILABLE, split.getEffectiveStockQty()));
        }
        if (split.getHoldQty().signum() > 0)
        {
            lines.add(transitionLine(++lineNo, source.getId(), STOCK_HOLD, split.getHoldQty()));
        }
        if (split.getScrapQty().signum() > 0)
        {
            lines.add(transitionLine(++lineNo, source.getId(), STOCK_SCRAP, split.getScrapQty()));
        }
        if (lines.isEmpty())
        {
            throw new ServiceException("OS_QC_QTY_INVALID: 本次判定没有任何可转换数量");
        }
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(record.getId());
        command.setInspNo(record.getQcNo());
        command.setEventKey(EVENT_RELEASE);
        command.setOperator(operator);
        command.setLines(lines);
        int written = inventoryPostingService.postQcStatusTransition(command);
        if (written == 0)
        {
            throw new ServiceException("OS_QC_TRANSITION_REPLAY: 库存转换流水已存在（可能上次判定中断），请核对质检记录后再操作");
        }
        if (written != lines.size())
        {
            throw new ServiceException("OS_QC_TRANSITION_PARTIAL: 库存转换流水仅写入 " + written + "/"
                    + lines.size() + " 行，请检查库存流水完整性");
        }
    }

    private QcTransitionLine transitionLine(int lineNo, Long sourceBalanceId, String toStatus, BigDecimal qty)
    {
        QcTransitionLine line = new QcTransitionLine();
        line.setLineNo(lineNo);
        line.setSourceBalanceId(sourceBalanceId);
        line.setFromStatus(STOCK_IQC_PENDING);
        line.setToStatus(toStatus);
        line.setQty(qty);
        return line;
    }

    /**
     * 第 2 步：客供用料按 (有效+报废) 计算应耗量，FIFO 扣减外协台账并回写用料行。
     *
     * @return 报废品对应的材料成本，供供应商责任时生成材料扣款
     */
    private BigDecimal applyBackflush(OsQcRecord record, OsReceipt receipt, OutsourceQtySplit split, String operator)
    {
        List<OsOrderMaterial> materials = orderMaterialMapper.selectList(new LambdaQueryWrapper<OsOrderMaterial>()
                .eq(OsOrderMaterial::getOrderDetailId, record.getOrderDetailId())
                .eq(OsOrderMaterial::getSupplyMode, DUTY_COMPANY)
                .orderByAsc(OsOrderMaterial::getLineNo));
        if (materials == null || materials.isEmpty())
        {
            return ZERO;
        }
        OsMaterialIssue issue = latestConfirmedIssue(record.getOrderId());
        if (issue == null || issue.getOutWarehouseId() == null)
        {
            throw new ServiceException("OS_QC_ISSUE_NOT_FOUND: 订单存在客供用料但未找到已确认发料单，无法确定外协台账仓库");
        }
        BigDecimal scrapMaterialCost = ZERO;
        for (OsOrderMaterial material : materials)
        {
            BigDecimal needConsume = OutsideCostCalculator.needConsume(split.getEffectiveStockQty(),
                    split.getScrapQty(), material.getPerQty(), material.getLossRate());
            if (needConsume.signum() > 0)
            {
                outsideStockService.deductFifo(buildBackflushCommand(record, receipt, issue, material, needConsume, operator));
            }
            BigDecimal materialScrap = OutsideCostCalculator.needConsume(ZERO, split.getScrapQty(),
                    material.getPerQty(), material.getLossRate());
            OsOrderMaterial update = new OsOrderMaterial();
            update.setId(material.getId());
            update.setConsumedQty(nz(material.getConsumedQty()).add(needConsume));
            update.setScrapQty(nz(material.getScrapQty()).add(materialScrap));
            update.setUpdateBy(operator);
            orderMaterialMapper.updateById(update);
            scrapMaterialCost = scrapMaterialCost.add(materialScrap.multiply(nz(material.getUnitCost())));
        }
        return scrapMaterialCost;
    }

    /**
     * 倒冲台账桶必须与该订单已确认发料单入仓时的桶一致（仓库/供应商/物料），
     * 因此仓库取最近一张已确认发料单的发料仓；无发料单时无法 FIFO，直接拒绝放行。
     */
    private OsMaterialIssue latestConfirmedIssue(Long orderId)
    {
        List<OsMaterialIssue> issues = issueMapper.selectList(new LambdaQueryWrapper<OsMaterialIssue>()
                .eq(OsMaterialIssue::getOrderId, orderId)
                .eq(OsMaterialIssue::getIssueStatus, ISSUE_CONFIRMED)
                .orderByDesc(OsMaterialIssue::getId));
        return issues == null || issues.isEmpty() ? null : issues.get(0);
    }

    private OutsideStockCommand buildBackflushCommand(OsQcRecord record, OsReceipt receipt, OsMaterialIssue issue,
            OsOrderMaterial material, BigDecimal qty, String operator)
    {
        OutsideStockCommand command = new OutsideStockCommand();
        command.setTxnType(TXN_BACKFLUSH_OUT);
        command.setBizType(BIZ_QC);
        command.setBizNo(record.getQcNo());
        command.setDocId(record.getId());
        command.setDocLineId(material.getId());
        command.setOperator(operator);
        command.setWarehouseSiteId(issue.getOutWarehouseId());
        command.setSupplierId(receipt.getSupplierId());
        command.setMaterialId(material.getMaterialId());
        command.setMaterialCode(material.getMaterialCode());
        command.setMaterialName(material.getMaterialName());
        command.setSpecModel(material.getSpecModel());
        command.setUnitId(material.getUnitId());
        command.setUnitName(material.getUnitName());
        command.setLotNo("");
        command.setLocationSiteId(0L);
        command.setQty(qty);
        return command;
    }

    /**
     * 第 3 步：收货明细/订单行/工序进度回写，收货明细倒冲状态置 DONE。
     */
    private void applyProgress(OsReceiptDetail receiptDetail, OsOrderDetail orderDetail, OutsourceQtySplit split,
            OsQcJudgeDTO dto, String operator)
    {
        BigDecimal rejected = nz(dto.getRejectedQty());
        OsReceiptDetail detailUpdate = new OsReceiptDetail();
        detailUpdate.setId(receiptDetail.getId());
        detailUpdate.setQualifiedQty(nz(receiptDetail.getQualifiedQty()).add(split.getEffectiveStockQty()));
        detailUpdate.setRejectedQty(nz(receiptDetail.getRejectedQty()).add(rejected));
        detailUpdate.setScrapQty(nz(receiptDetail.getScrapQty()).add(split.getScrapQty()));
        detailUpdate.setBackflushStatus(BACKFLUSH_DONE);
        detailUpdate.setUpdateBy(operator);
        receiptDetailMapper.updateById(detailUpdate);

        OsOrderDetail orderUpdate = new OsOrderDetail();
        orderUpdate.setId(orderDetail.getId());
        orderUpdate.setQualifiedQty(nz(orderDetail.getQualifiedQty()).add(split.getEffectiveStockQty()));
        orderUpdate.setRejectedQty(nz(orderDetail.getRejectedQty()).add(rejected));
        orderUpdate.setScrapQty(nz(orderDetail.getScrapQty()).add(split.getScrapQty()));
        orderUpdate.setUpdateBy(operator);
        orderDetailMapper.updateById(orderUpdate);

        if (receiptDetail.getOrderOperationId() != null)
        {
            OsOrderOperation operation = orderOperationMapper.selectById(receiptDetail.getOrderOperationId());
            if (operation == null)
            {
                throw new ServiceException("OS_QC_OPERATION_NOT_FOUND: 收货行关联的委外工序不存在");
            }
            OsOrderOperation operationUpdate = new OsOrderOperation();
            operationUpdate.setId(operation.getId());
            operationUpdate.setCompletedQty(nz(operation.getCompletedQty()).add(split.getEffectiveStockQty()));
            operationUpdate.setUpdateBy(operator);
            orderOperationMapper.updateById(operationUpdate);
        }
    }

    /**
     * 第 4 步：企业模具累加模次（有效+报废按穴数向上取整），达到寿命生成 MOLD_LIFE 预警。
     */
    private void applyMolds(OsQcRecord record, OsReceipt receipt, OutsourceQtySplit split, String operator)
    {
        List<OsOrderMold> molds = moldMapper.selectList(new LambdaQueryWrapper<OsOrderMold>()
                .eq(OsOrderMold::getOrderDetailId, record.getOrderDetailId()));
        if (molds == null || molds.isEmpty())
        {
            return;
        }
        LocalDate today = LocalDate.now();
        for (OsOrderMold mold : molds)
        {
            if (!MOLD_OWNER_COMPANY.equals(mold.getMoldOwner()))
            {
                continue;
            }
            int cavityCount = mold.getCavityCount() == null ? 0 : mold.getCavityCount();
            int delta = OutsideCostCalculator.shotsDelta(split.getEffectiveStockQty(), split.getScrapQty(), cavityCount);
            int accumulated = (mold.getAccumulatedShots() == null ? 0 : mold.getAccumulatedShots()) + delta;
            if (delta > 0)
            {
                OsOrderMold update = new OsOrderMold();
                update.setId(mold.getId());
                update.setAccumulatedShots(accumulated);
                update.setUpdateBy(operator);
                moldMapper.updateById(update);
            }
            int lifeShots = mold.getLifeShots() == null ? 0 : mold.getLifeShots();
            if (lifeShots > 0 && accumulated >= lifeShots)
            {
                createMoldLifeAlert(record, receipt, mold, accumulated, lifeShots, today, operator);
            }
        }
    }

    private void createMoldLifeAlert(OsQcRecord record, OsReceipt receipt, OsOrderMold mold, int accumulated,
            int lifeShots, LocalDate today, String operator)
    {
        String alertKey = record.getOrderId() + ":" + ALERT_MOLD_LIFE + ":" + mold.getId();
        if (alertLogMapper.selectByAlertKey(alertKey) != null)
        {
            return;
        }
        OsAlertLog alert = new OsAlertLog();
        alert.setAlertNo(businessCodeService.generate(RULE_ALERT));
        alert.setAlertType(ALERT_MOLD_LIFE);
        alert.setAlertLevel(ALERT_LEVEL_ERROR);
        alert.setAlertKey(alertKey);
        alert.setOrderId(record.getOrderId());
        alert.setOrderDetailId(record.getOrderDetailId());
        alert.setSupplierId(receipt.getSupplierId());
        alert.setAlertMessage("模具[" + (StringUtils.hasText(mold.getAssetCode()) ? mold.getAssetCode() : mold.getId())
                + "]累计模次 " + accumulated + " 已达寿命 " + lifeShots);
        alert.setAlertDate(today);
        alert.setHandleStatus(ALERT_UNHANDLED);
        alert.setCreateBy(operator);
        alert.setUpdateBy(operator);
        try
        {
            alertLogMapper.insert(alert);
        }
        catch (DuplicateKeyException e)
        {
            // 仅消化 uk_os_alert_key 并发冲突；alert_no 撞号必须显式失败，避免静默丢预警
            if (alertLogMapper.selectByAlertKey(alertKey) == null)
            {
                throw e;
            }
        }
    }

    /**
     * 第 5 步：生成加工费与材料扣款。(receipt_detail_id, fee_type) 唯一键兜底幂等。
     */
    private void applyCosts(OsQcRecord record, OsReceipt receipt, OsOrderDetail orderDetail, OutsourceQtySplit split,
            BigDecimal scrapMaterialCost, String dutyParty, String operator)
    {
        LocalDate bizDate = receipt.getReceiptDate() == null ? LocalDate.now() : receipt.getReceiptDate();
        BigDecimal payableQty = DUTY_COMPANY.equals(dutyParty)
                ? split.getEffectiveStockQty().add(split.getScrapQty()) : split.getEffectiveStockQty();
        BigDecimal unitPrice = nz(orderDetail.getUnitPrice());
        BigDecimal amount = payableQty.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
        BigDecimal untaxed = amount.divide(ONE.add(nz(orderDetail.getTaxRate())), 2, RoundingMode.HALF_UP);
        insertCost(record, receipt, FEE_PROCESSING, payableQty, unitPrice, amount, untaxed,
                dutyParty, bizDate, operator);
        if (DUTY_SUPPLIER.equals(dutyParty) && split.getScrapQty().signum() > 0)
        {
            BigDecimal deductAmount = scrapMaterialCost.setScale(2, RoundingMode.HALF_UP).negate();
            BigDecimal deductUnitPrice = scrapMaterialCost.divide(split.getScrapQty(), 6, RoundingMode.HALF_UP);
            insertCost(record, receipt, FEE_MATERIAL_DEDUCT, split.getScrapQty(), deductUnitPrice,
                    deductAmount, deductAmount, dutyParty, bizDate, operator);
        }
    }

    private void insertCost(OsQcRecord record, OsReceipt receipt, String feeType, BigDecimal qty,
            BigDecimal unitPrice, BigDecimal amount, BigDecimal untaxedAmount, String dutyParty,
            LocalDate bizDate, String operator)
    {
        assertPeriodOpen(receipt.getSupplierId(), bizDate);
        OsCostRecord cost = new OsCostRecord();
        cost.setCostNo(businessCodeService.generate(RULE_COST));
        cost.setOrderId(record.getOrderId());
        cost.setOrderDetailId(record.getOrderDetailId());
        cost.setReceiptDetailId(record.getReceiptDetailId());
        cost.setSupplierId(receipt.getSupplierId());
        cost.setFeeType(feeType);
        cost.setQty(qty);
        cost.setUnitPrice(unitPrice);
        cost.setAmount(amount);
        cost.setUntaxedAmount(untaxedAmount);
        cost.setDutyParty(dutyParty);
        cost.setBizDate(bizDate);
        cost.setReconcileStatus(RECONCILE_UNRECONCILED);
        cost.setCreateBy(operator);
        cost.setUpdateBy(operator);
        try
        {
            costRecordMapper.insert(cost);
        }
        catch (DuplicateKeyException e)
        {
            // 仅吞掉 (receipt_detail_id, fee_type) 幂等冲突；cost_no 撞号必须显式失败，避免静默丢应付
            OsCostRecord existing = costRecordMapper.selectOne(new LambdaQueryWrapper<OsCostRecord>()
                    .eq(OsCostRecord::getReceiptDetailId, record.getReceiptDetailId())
                    .eq(OsCostRecord::getFeeType, feeType)
                    .last("limit 1"));
            if (existing == null)
            {
                throw e;
            }
        }
    }

    private OsOrder lockOrder(Long orderId)
    {
        if (orderId == null)
        {
            throw new ServiceException("OS_QC_ORDER_NOT_FOUND: 质检记录未关联委外订单");
        }
        OsOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null)
        {
            throw new ServiceException("OS_QC_ORDER_NOT_FOUND: 质检记录关联的委外订单不存在");
        }
        return order;
    }

    /**
     * 第 6 步：质检记录收尾，判定人/时间与三量落库，状态由 PENDING 收转为 PASSED/PARTIAL。
     */
    private void finalizeRecord(OsQcRecord record, OsQcJudgeDTO dto, OutsourceQtySplit split,
            String dutyParty, String operator)
    {
        record.setQualifiedQty(split.getEffectiveStockQty());
        record.setRejectedQty(nz(dto.getRejectedQty()));
        record.setScrapQty(split.getScrapQty());
        record.setDutyParty(dutyParty);
        record.setDisposeMethod(dto.getDisposeMethod());
        if (!QC_RESULT_NOT_REQUIRED.equals(record.getQcResult()))
        {
            record.setQcResult(nz(dto.getRejectedQty()).signum() > 0 ? QC_RESULT_PARTIAL : QC_RESULT_PASSED);
        }
        record.setInspectBy(operator);
        record.setInspectTime(new Date());
        record.setRemark(dto.getRemark());
        record.setUpdateBy(operator);
        qcRecordMapper.updateById(record);
    }

    private InventoryBalance findPendingBalance(OsReceipt receipt, OsReceiptDetail receiptDetail)
    {
        List<InventoryBalance> rows = balanceMapper.selectList(new LambdaQueryWrapper<InventoryBalance>()
                .eq(InventoryBalance::getMaterialId, receiptDetail.getMaterialId())
                .eq(InventoryBalance::getWarehouseSiteId, receipt.getWarehouseId())
                .eq(InventoryBalance::getLocationSiteId, receiptDetail.getLocationSiteId())
                .eq(InventoryBalance::getLotNo, normalizeLotNo(receiptDetail.getLotNo()))
                .eq(InventoryBalance::getStockStatus, STOCK_IQC_PENDING)
                .orderByDesc(InventoryBalance::getId));
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }

    private static String resolveDutyParty(String dutyParty)
    {
        if (!StringUtils.hasText(dutyParty))
        {
            return DUTY_COMPANY;
        }
        String trimmed = dutyParty.trim();
        if (!DUTY_COMPANY.equals(trimmed) && !DUTY_SUPPLIER.equals(trimmed))
        {
            throw new ServiceException("OS_QC_DUTY_INVALID: 责任方只能是 COMPANY/SUPPLIER");
        }
        return trimmed;
    }

    private static String normalizeLotNo(String lotNo)
    {
        return StringUtils.hasText(lotNo) ? lotNo.trim() : "";
    }

    /**
     * 已确认对账的账期不再接受新费用（规格 5.8-2）；锁对账单行与确认互斥，
     * 避免并发窗口内迟到费用落入刚确认的账期。
     */
    private void assertPeriodOpen(Long supplierId, LocalDate bizDate)
    {
        String period = bizDate.format(PERIOD_FORMATTER);
        OsReconcileStatement statement = statementMapper.selectBySupplierPeriodForUpdate(supplierId, period);
        if (statement != null && isStatementClosed(statement.getStatementStatus()))
        {
            throw new ServiceException("OS_COST_PERIOD_CLOSED: 供应商账期 " + period
                    + " 已确认对账，新费用不得落入该账期");
        }
    }

    private static boolean isStatementClosed(String statementStatus)
    {
        return DOC_CONFIRMED.equals(statementStatus) || DOC_INVOICED.equals(statementStatus)
                || DOC_PARTIAL_PAID.equals(statementStatus) || DOC_PAID.equals(statementStatus);
    }

    private static BigDecimal nz(BigDecimal value)
    {
        return value == null ? ZERO : value;
    }
}
