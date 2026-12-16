package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Acceptance;
import com.bory.gad.purchase.domain.AcceptanceLine;
import com.bory.gad.purchase.domain.StockInbound;
import com.bory.gad.purchase.domain.StockInboundLine;
import com.bory.gad.purchase.dto.StockInboundQuery;
import com.bory.gad.purchase.dto.StockInboundUpsertRequest;
import com.bory.gad.purchase.mapper.AcceptanceLineMapper;
import com.bory.gad.purchase.mapper.AcceptanceMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.mapper.StockInboundLineMapper;
import com.bory.gad.purchase.mapper.StockInboundMapper;
import com.bory.gad.purchase.service.StockInboundService;
import com.bory.gad.purchase.vo.StockInboundLineVO;
import com.bory.gad.purchase.vo.StockInboundVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 行政入库服务实现（GAD-02.1.7，矩阵 02.5.3.2.5）。
 *
 * <p>事务边界：写侧方法标注 {@code @Transactional(rollbackFor = Exception.class)}，由控制器经
 * 接口代理进入，方法内部只做普通私有调用，不自调用带事务的方法，避免事务代理被绕过。
 *
 * <p>确认过账在同一事务里按固定顺序完成：主表 CAS → 验收行入库量 → 库存余额增量
 * → 库存流水（每行一条）→ 请购已入库量回写 → 验收单入库维度重算 → 状态日志 + 审核留痕
 * → 幂等记录。库存流水与余额绝不跨事务分离（矩阵 D09 / IN-X07），任一步失败整体回滚。
 *
 * <p>库位口径：{@code gad_stock_balance} 的维度唯一键含 {@code location_id}，而该列可空，
 * MySQL 唯一索引允许多行 NULL，会出现同维度双行（02.1.7 §7.2 K1）。本切片统一以
 * <b>0 号库位</b> 表示「未指定地点」、空串表示「无批次」，写入与读取同一口径。
 */
@Service
public class StockInboundServiceImpl implements StockInboundService {

    private static final String BIZ = StockInbound.NUMBER_BUSINESS_TYPE;

    private static final String LABEL = "入库单";

    /** 未指定库存地点的归一值（避免 NULL 破坏维度唯一键）。 */
    private static final long UNASSIGNED_LOCATION = 0L;

    private final StockInboundMapper stockInboundMapper;

    private final StockInboundLineMapper stockInboundLineMapper;

    private final AcceptanceMapper acceptanceMapper;

    private final AcceptanceLineMapper acceptanceLineMapper;

    private final ArrivalMapper arrivalMapper;

    private final AcceptanceTxService acceptanceTxService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockInboundServiceImpl(StockInboundMapper stockInboundMapper,
                                   StockInboundLineMapper stockInboundLineMapper,
                                   AcceptanceMapper acceptanceMapper,
                                   AcceptanceLineMapper acceptanceLineMapper,
                                   ArrivalMapper arrivalMapper,
                                   AcceptanceTxService acceptanceTxService,
                                   AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver,
                                   BusinessNumberGenerator numberGenerator) {
        this.stockInboundMapper = stockInboundMapper;
        this.stockInboundLineMapper = stockInboundLineMapper;
        this.acceptanceMapper = acceptanceMapper;
        this.acceptanceLineMapper = acceptanceLineMapper;
        this.arrivalMapper = arrivalMapper;
        this.acceptanceTxService = acceptanceTxService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ---------------------------------------------------------------------- 读侧

    @Override
    public IPage<StockInboundVO> page(StockInboundQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<StockInbound> wrapper = Wrappers.<StockInbound>lambdaQuery()
                .eq(StockInbound::getCompanyId, query.getCompanyId())
                .eq(query.getReceiptId() != null, StockInbound::getReceiptId, query.getReceiptId())
                .eq(query.getTaskId() != null, StockInbound::getTaskId, query.getTaskId())
                .eq(query.getRequestId() != null, StockInbound::getRequestId, query.getRequestId())
                .eq(StringUtils.hasText(query.getStatus()), StockInbound::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getReviewStatus()), StockInbound::getReviewStatus,
                        trim(query.getReviewStatus()));
        LocalDateTime start = ArrivalTxService.parseDateTime(query.getInboundDateFrom(), "入库起始日期");
        if (start != null) {
            wrapper.ge(StockInbound::getInboundDate, start);
        }
        LocalDateTime end = ArrivalTxService.parseDateTime(query.getInboundDateTo(), "入库截止日期");
        if (end != null) {
            wrapper.lt(StockInbound::getInboundDate, trim(query.getInboundDateTo()).length() <= 10
                    ? end.plusDays(1) : end);
        }
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.like(StockInbound::getInboundNo, keyword);
        }
        wrapper.orderByDesc(StockInbound::getInboundDate).orderByDesc(StockInbound::getId);
        IPage<StockInbound> source = stockInboundMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(row -> toVO(row, false, actionsOf(row)));
    }

    @Override
    public StockInboundVO detail(Long companyId, Long id) {
        StockInbound inbound = require(companyId, id);
        return toVO(inbound, true, actionsOf(inbound));
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return actionsOf(require(companyId, id));
    }

    private List<String> actionsOf(StockInbound inbound) {
        List<String> actions = new ArrayList<>();
        if (!StockInbound.STATUS_DRAFT.equals(inbound.getStatus())) {
            return actions;
        }
        String review = inbound.getReviewStatus();
        if (StockInbound.REVIEW_NOT_REQUIRED.equals(review) || StockInbound.REVIEW_REJECTED.equals(review)) {
            actions.add(SupplyActions.SUBMIT);
            actions.add(SupplyActions.CANCEL);
        } else if (StockInbound.REVIEW_PENDING.equals(review)) {
            // 自审禁止：提交人拿不到确认/退回动作
            if (!Objects.equals(inbound.getOperatorId(), OperatorContext.current().getOperatorId())) {
                actions.add(SupplyActions.CONFIRM);
                actions.add(SupplyActions.REJECT);
            }
            actions.add(SupplyActions.CANCEL);
        }
        return actions;
    }

    // ---------------------------------------------------------------------- 建单

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(StockInboundUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long receiptId = ValueFormats.requireId(request.getReceiptId(), "来源验收单");
        // 规则 3：验收审核通过前不得入库——服务端二次校验来源单据状态，不看前端传值
        Map<String, Object> anchor = requireAcceptedReceipt(companyId, receiptId);
        String fingerprint = fingerprint(companyId, receiptId, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return ValueFormats.id(replayed);
        }
        StockInbound existing = stockInboundMapper.selectOne(Wrappers.<StockInbound>lambdaQuery()
                .eq(StockInbound::getCompanyId, companyId)
                .eq(StockInbound::getReceiptId, receiptId)
                .last("LIMIT 1"));
        if (existing != null && !StockInbound.STATUS_DRAFT.equals(existing.getStatus())) {
            throw new ServiceException("该验收单的入库单已" + statusText(existing.getStatus())
                    + "，不能重复生成入库单");
        }
        if (existing != null) {
            // 草稿重建同样走乐观锁：缺版本或版本过期都不接受
            OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
            assertVersion(existing, request.getVersion());
        }
        List<AcceptanceLine> sources = resolveSourceLines(companyId, receiptId, request.getLines());
        StockInbound inbound = existing == null ? new StockInbound() : existing;
        inbound.setCompanyId(companyId);
        inbound.setReceiptId(receiptId);
        inbound.setAcceptanceId(receiptId);
        inbound.setTaskId(asLong(anchor.get("taskId")));
        inbound.setRequestId(asLong(anchor.get("requestId")));
        inbound.setInboundDate(ArrivalTxService.orNow(request.getInboundDate(), "入库时间"));
        inbound.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
        inbound.setOperatorId(operator.getOperatorId());
        inbound.setTotalQty(total(sources, request.getLines()));
        // 曾被退回的草稿重编不抹掉退回态（提交动作会从 REJECTED 重新进入 PENDING）
        inbound.setReviewStatus(existing != null && StockInbound.REVIEW_REJECTED.equals(existing.getReviewStatus())
                ? StockInbound.REVIEW_REJECTED : StockInbound.REVIEW_NOT_REQUIRED);
        inbound.setVersionNo(existing == null ? null : request.getVersion());
        inbound.setStatus(StockInbound.STATUS_DRAFT);
        inbound.setDelFlag("0");
        List<StockInboundLine> lines = buildLines(companyId, sources, request.getLines());
        if (existing == null) {
            inbound.setInboundNo(numberGenerator.next(BIZ, null));
            inbound.setCreatedAt(LocalDateTime.now());
            try {
                stockInboundMapper.insert(inbound);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("该验收单已存在入库单或入库单号并发冲突，请刷新后重试");
            }
        } else {
            int rows = stockInboundMapper.updateById(inbound);
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            stockInboundLineMapper.deleteDraftLines(companyId, inbound.getId());
        }
        LocalDateTime now = LocalDateTime.now();
        int lineNo = 1;
        for (StockInboundLine line : lines) {
            line.setInboundId(inbound.getId());
            line.setLineNo(lineNo++);
            line.setCreatedAt(now);
            stockInboundLineMapper.insert(line);
        }
        auditTrail.logStatus(companyId, BIZ, inbound.getId(), StatusLog.DIM_BUSINESS,
                existing == null ? null : StockInbound.STATUS_DRAFT, StockInbound.STATUS_DRAFT,
                existing == null ? "CREATE" : "EDIT", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, inbound.getId(), companyId, operator.getOperatorId());
        return ValueFormats.id(inbound.getId());
    }

    /** 来源验收单必须是「已验收通过 + 未关闭 + 入库未完成」，否则拒绝建单。 */
    private Map<String, Object> requireAcceptedReceipt(Long companyId, Long receiptId) {
        Map<String, Object> anchor = acceptanceMapper.selectReceiptAnchor(companyId, receiptId);
        if (anchor == null) {
            throw new ServiceException("来源验收单不存在或无权访问");
        }
        String status = str(anchor.get("status"));
        if (!Acceptance.STATUS_ACCEPTED.equals(status)) {
            throw new ServiceException("验收单尚未复核通过（当前 " + status + "），不能生成入库单");
        }
        if ("1".equals(str(anchor.get("closedFlag")))) {
            throw new ServiceException("验收单已关闭，不能再入库");
        }
        if (Acceptance.INBOUND_COMPLETED.equals(str(anchor.get("inboundStatus")))) {
            throw new ServiceException("验收单合格量已全部入库");
        }
        return anchor;
    }

    /** 明细来源：前端指定行则按指定量，未指定则整单可入库量全量入库。 */
    private List<AcceptanceLine> resolveSourceLines(Long companyId, Long receiptId,
                                                    List<StockInboundUpsertRequest.Line> requested) {
        List<AcceptanceLine> candidates = stockInboundLineMapper.selectInboundableLines(companyId, receiptId);
        if (candidates.isEmpty()) {
            throw new ServiceException("来源验收单没有可入库明细（合格量已全部入库或行未验收通过）");
        }
        if (requested == null || requested.isEmpty()) {
            return candidates;
        }
        if (requested.size() > candidates.size()) {
            throw new ServiceException("入库行数超过验收单可入库行数");
        }
        Map<Long, AcceptanceLine> index = new HashMap<>();
        for (AcceptanceLine line : candidates) {
            index.put(line.getId(), line);
        }
        Set<Long> picked = new HashSet<>();
        List<AcceptanceLine> result = new ArrayList<>();
        for (StockInboundUpsertRequest.Line input : requested) {
            Long lineId = ValueFormats.requireId(input.getReceiptLineId(), "验收明细");
            AcceptanceLine source = index.get(lineId);
            if (source == null) {
                throw new ServiceException("验收明细 " + lineId + " 不属于该验收单或已无可入库余量");
            }
            if (!picked.add(lineId)) {
                throw new ServiceException("同一条验收明细不能拆多行入库");
            }
            BigDecimal qty = ValueFormats.requirePositive(input.getInboundQty(), "入库数量");
            BigDecimal remaining = nvl(source.getQualifiedQty()).subtract(nvl(source.getInventoryQty()));
            if (qty.compareTo(remaining) > 0) {
                throw new ServiceException("入库数量超过该明细可入库余量 " + remaining.toPlainString());
            }
            result.add(source);
        }
        return result;
    }

    private List<StockInboundLine> buildLines(Long companyId, List<AcceptanceLine> sources,
                                              List<StockInboundUpsertRequest.Line> requested) {
        Map<Long, BigDecimal> quantities = new HashMap<>();
        if (requested != null) {
            for (StockInboundUpsertRequest.Line input : requested) {
                quantities.put(input.getReceiptLineId(), input.getInboundQty());
            }
        }
        List<StockInboundLine> lines = new ArrayList<>();
        for (AcceptanceLine source : sources) {
            BigDecimal qty = quantities.get(source.getId());
            if (qty == null) {
                qty = nvl(source.getQualifiedQty()).subtract(nvl(source.getInventoryQty()));
            }
            StockInboundLine line = new StockInboundLine();
            line.setReceiptLineId(source.getId());
            line.setRequestLineId(source.getRequestLineId());
            line.setItemId(source.getItemId());
            line.setLocationId(source.getTargetLocationId() == null
                    ? UNASSIGNED_LOCATION : source.getTargetLocationId());
            line.setLotNo(source.getLotNo() == null ? "" : source.getLotNo());
            line.setUnitCode(source.getUnitCode());
            line.setInboundQty(qty);
            line.setUnitCost(source.getUnitPrice());
            line.setAmount(source.getUnitPrice() == null ? null
                    : source.getUnitPrice().multiply(qty).setScale(6, RoundingMode.HALF_UP));
            applyStockUnit(line, companyId, source.getRequestLineId(), qty, source.getUnitPrice());
            lines.add(line);
        }
        return lines;
    }

    /** 库存单位与换算系数取请购明细口径，缺省按 1:1（入库量即库存量）。 */
    private void applyStockUnit(StockInboundLine line, Long companyId, Long requestLineId,
                                BigDecimal qty, BigDecimal unitPrice) {
        Map<String, Object> anchor = requestLineId == null ? null
                : arrivalMapper.selectRequestLineAnchor(companyId, requestLineId);
        String stockUnit = anchor == null ? null : str(anchor.get("stockUnitCode"));
        BigDecimal factor = anchor == null ? null : asDecimal(anchor.get("conversionFactor"));
        if (!StringUtils.hasText(stockUnit)) {
            stockUnit = line.getUnitCode();
        }
        if (factor == null || factor.compareTo(BigDecimal.ZERO) <= 0) {
            factor = BigDecimal.ONE;
        }
        line.setStockUnitCode(stockUnit);
        line.setConversionFactor(factor);
        if (unitPrice != null) {
            // 换算系数口径：1 验收单位 = factor 库存单位，故库存单位成本 = 验收单价 ÷ factor；
            // 金额不变（单价 × 验收量 = 库存单位成本 × 库存量）
            line.setUnitCost(unitPrice.divide(factor, 6, RoundingMode.HALF_UP));
        }
    }

    // ---------------------------------------------------------------------- 状态动作

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockInbound current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!StockInbound.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿入库单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "SUBMIT", str(companyId), str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<StockInboundLine> lines = stockInboundLineMapper.selectByInbound(id);
        if (lines.isEmpty()) {
            throw new ServiceException("入库明细为空，不能提交复核");
        }
        requireAcceptedReceipt(companyId, current.getReceiptId());
        int rows = stockInboundMapper.submit(companyId, id, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                current.getReviewStatus(), StockInbound.REVIEW_PENDING, "SUBMIT", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 确认过账（矩阵 IN-T03）：审核维度与业务维度同事务推进，等价于「已过账」。
     *
     * <p>自审禁止：本表无 created_by，提交人口径落在 {@code operator_id}，据此比对当前登录人。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long id, Integer version, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockInbound current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!StockInbound.STATUS_DRAFT.equals(current.getStatus())
                || !StockInbound.REVIEW_PENDING.equals(current.getReviewStatus())) {
            throw new ServiceException("仅待复核的草稿入库单可确认过账，当前 "
                    + current.getStatus() + "/" + current.getReviewStatus());
        }
        if (Objects.equals(current.getOperatorId(), operator.getOperatorId())) {
            throw new ServiceException("不能确认本人提交的入库单，请由其他确认人处理");
        }
        String comment = ValueFormats.trimToNull(remark, 500, "确认意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CONFIRM", str(companyId), str(id),
                str(version), comment == null ? "" : comment));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // 入库前置的第二次校验：草稿存续期间验收单可能被驳回/关闭
        requireAcceptedReceipt(companyId, current.getReceiptId());
        List<StockInboundLine> lines = stockInboundLineMapper.selectByInbound(id);
        if (lines.isEmpty()) {
            throw new ServiceException("入库明细缺失，无法过账");
        }
        int rows = stockInboundMapper.confirm(companyId, id, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime postedAt = LocalDateTime.now();
        for (StockInboundLine line : lines) {
            postLine(companyId, current, line, operator, postedAt);
        }
        // 原子性断言（IN-X07）：流水条数必须与明细条数一致，否则整事务回滚
        long posted = stockInboundMapper.countTransactionsOfInbound(companyId, id);
        if (posted != lines.size()) {
            throw new ServiceException("库存流水条数与入库明细不一致（" + posted + "/" + lines.size() + "），已回滚");
        }
        acceptanceTxService.recalcInboundDimension(companyId, current.getReceiptId(), operator);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                StockInbound.REVIEW_PENDING, StockInbound.REVIEW_APPROVED, "APPROVE", operator, comment);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                StockInbound.STATUS_DRAFT, StockInbound.STATUS_CONFIRMED, "CONFIRM", operator, comment);
        auditTrail.logReview(companyId, BIZ, id, current.getInboundNo(), "APPROVED",
                StockInbound.STATUS_DRAFT, StockInbound.STATUS_CONFIRMED, operator, comment, "INBOUND");
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    /** 单行过账：验收行入库量 → 余额增量 → 流水 → 请购已入库量，全部在确认事务内。 */
    private void postLine(Long companyId, StockInbound inbound, StockInboundLine line,
                          OperatorContext operator, LocalDateTime postedAt) {
        BigDecimal qty = ValueFormats.requirePositive(line.getInboundQty(), "入库数量");
        BigDecimal factor = line.getConversionFactor() == null
                || line.getConversionFactor().compareTo(BigDecimal.ZERO) <= 0
                ? BigDecimal.ONE : line.getConversionFactor();
        BigDecimal stockQty = qty.multiply(factor).setScale(6, RoundingMode.HALF_UP);
        if (stockQty.signum() <= 0) {
            throw new ServiceException("第 " + line.getLineNo() + " 行入库数量换算后为 0，无法过账");
        }
        int moved = acceptanceLineMapper.accumulateInbound(companyId, inbound.getReceiptId(),
                line.getReceiptLineId(), qty);
        if (moved <= 0) {
            throw new ServiceException("第 " + line.getLineNo() + " 行超出验收合格余量，入库失败");
        }
        Long locationId = line.getLocationId() == null ? UNASSIGNED_LOCATION : line.getLocationId();
        String lotNo = line.getLotNo() == null ? "" : line.getLotNo();
        String unitCode = StringUtils.hasText(line.getStockUnitCode())
                ? line.getStockUnitCode() : line.getUnitCode();
        BigDecimal amount = line.getAmount();
        BigDecimal before = applyBalance(companyId, line, locationId, lotNo, unitCode, stockQty, amount, postedAt);
        BigDecimal after = before.add(stockQty);
        stockInboundMapper.insertStockTransaction(IdWorker.getId(), companyId,
                transactionNo(inbound.getId(), line.getLineNo()), inbound.getId(), line.getId(),
                line.getItemId(), locationId, lotNo, stockQty, unitCode, line.getUnitCost(), amount,
                before, after, idempotencyKey(inbound.getId(), line.getLineNo()), postedAt,
                operator.getOperatorId());
        if (line.getRequestLineId() != null) {
            // 跨切片回写：请购明细已入库量（裸 SQL，谓词带 company_id + del_flag）
            acceptanceLineMapper.addRequestStockedQty(companyId, line.getRequestLineId(), stockQty);
        }
    }

    /**
     * 余额增量：先按维度锁行，有行则原子累加，无行则插入（location_id 归一为 0，杜绝 NULL 双行）。
     *
     * @return 变动前的现存数量（供流水 balance_before/after）
     */
    private BigDecimal applyBalance(Long companyId, StockInboundLine line, Long locationId, String lotNo,
                                    String unitCode, BigDecimal stockQty, BigDecimal amount,
                                    LocalDateTime postedAt) {
        Map<String, Object> existing = stockInboundMapper.selectBalanceForUpdate(companyId,
                line.getItemId(), locationId, lotNo);
        if (existing == null) {
            try {
                stockInboundMapper.insertBalance(IdWorker.getId(), companyId, line.getItemId(), locationId,
                        lotNo, unitCode, stockQty, line.getUnitCost(), amount, postedAt);
                return BigDecimal.ZERO;
            } catch (DuplicateKeyException ex) {
                // 并发下他人已建同维度余额行：改用累加路径，避免唯一键冲突中断整单
                existing = stockInboundMapper.selectBalanceForUpdate(companyId, line.getItemId(), locationId, lotNo);
                if (existing == null) {
                    throw new ServiceException("库存余额并发更新冲突，请刷新后重试");
                }
            }
        }
        BigDecimal before = nvl(asDecimal(existing.get("onHandQty")));
        int rows = stockInboundMapper.updateBalanceIncrement(companyId,
                asLong(existing.get("balanceId")), stockQty, amount, unitCode, postedAt);
        if (rows <= 0) {
            throw new ServiceException("库存余额更新失败，已回滚");
        }
        return before;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockInbound current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!StockInbound.REVIEW_PENDING.equals(current.getReviewStatus())) {
            throw new ServiceException("仅待复核入库单可退回，当前审核态：" + current.getReviewStatus());
        }
        if (Objects.equals(current.getOperatorId(), operator.getOperatorId())) {
            throw new ServiceException("不能退回本人提交的入库单");
        }
        String text = ValueFormats.requireText(reason, "退回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        int rows = stockInboundMapper.reject(companyId, id, text, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_REVIEW,
                StockInbound.REVIEW_PENDING, StockInbound.REVIEW_REJECTED, "REJECT", operator, text);
        auditTrail.logReview(companyId, BIZ, id, current.getInboundNo(), "REJECTED",
                current.getStatus(), current.getStatus(), operator, text, "INBOUND");
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, Long id, Integer version, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockInbound current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, LABEL);
        assertVersion(current, version);
        if (!StockInbound.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("已生效的入库单不能取消，请走库存冲销（02.5.3.2.5 IN-X10）");
        }
        String text = ValueFormats.requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id),
                str(version), text));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        int rows = stockInboundMapper.cancel(companyId, id);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                StockInbound.STATUS_DRAFT, StockInbound.STATUS_CANCELLED, "CANCEL", operator, text);
        idempotencyGuard.record(BIZ, key, fingerprint, id, companyId, operator.getOperatorId());
    }

    // ---------------------------------------------------------------------- 工具

    /** 流水号/幂等键都是确定性的：同一入库行重放必然同键，由唯一索引最终拦截重复过账。 */
    private static String transactionNo(Long inboundId, Integer lineNo) {
        return "GAD-ST-" + inboundId + "-" + lineNo;
    }

    private static String idempotencyKey(Long inboundId, Integer lineNo) {
        return "GAD-SI:" + inboundId + ":" + lineNo;
    }

    private StockInbound require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或入库单ID");
        }
        StockInbound inbound = stockInboundMapper.selectOne(Wrappers.<StockInbound>lambdaQuery()
                .eq(StockInbound::getId, id)
                .eq(StockInbound::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (inbound == null) {
            throw new ServiceException("入库单不存在或无权访问");
        }
        return inbound;
    }

    private static void assertVersion(StockInbound current, Integer version) {
        if (current.getVersionNo() == null || !current.getVersionNo().equals(version)) {
            throw new ServiceException("入库单已被他人更新，请刷新后重试");
        }
    }

    private String fingerprint(Long companyId, Long receiptId, StockInboundUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, "CREATE", str(companyId), str(receiptId),
                str(request.getVersion()), request.getInboundDate() == null ? "" : request.getInboundDate()));
        if (request.getLines() != null) {
            for (StockInboundUpsertRequest.Line line : request.getLines()) {
                parts.add(Arrays.asList(str(line.getReceiptLineId()),
                        line.getInboundQty() == null ? "" : line.getInboundQty().toPlainString()).toString());
            }
        }
        return RequestFingerprint.of(parts);
    }

    private StockInboundVO toVO(StockInbound inbound, boolean withLines, List<String> actions) {
        StockInboundVO vo = new StockInboundVO();
        vo.setId(ValueFormats.id(inbound.getId()));
        vo.setCompanyId(ValueFormats.id(inbound.getCompanyId()));
        vo.setInboundNo(inbound.getInboundNo());
        vo.setReceiptId(ValueFormats.id(inbound.getReceiptId()));
        vo.setAcceptanceId(ValueFormats.id(inbound.getAcceptanceId()));
        vo.setTaskId(ValueFormats.id(inbound.getTaskId()));
        vo.setRequestId(ValueFormats.id(inbound.getRequestId()));
        vo.setInboundDate(ValueFormats.dateTime(inbound.getInboundDate()));
        vo.setStatus(inbound.getStatus());
        vo.setReviewStatus(inbound.getReviewStatus());
        vo.setOperatorId(ValueFormats.id(inbound.getOperatorId()));
        vo.setReviewerId(ValueFormats.id(inbound.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(inbound.getReviewedAt()));
        vo.setConfirmedBy(ValueFormats.id(inbound.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(inbound.getConfirmedAt()));
        vo.setTotalQty(ValueFormats.decimal(inbound.getTotalQty()));
        vo.setRemark(inbound.getRemark());
        vo.setVersion(inbound.getVersionNo());
        vo.setCreatedAt(ValueFormats.dateTime(inbound.getCreatedAt()));
        vo.setAvailableActions(actions);
        if (withLines) {
            vo.setReceiptNo(receiptNo(inbound.getCompanyId(), inbound.getReceiptId()));
            Map<Long, AcceptanceLine> sources = new HashMap<>();
            for (AcceptanceLine line : acceptanceLineMapper.selectByReceipt(inbound.getReceiptId())) {
                sources.put(line.getId(), line);
            }
            List<StockInboundLineVO> lines = new ArrayList<>();
            for (StockInboundLine line : stockInboundLineMapper.selectByInbound(inbound.getId())) {
                lines.add(toLineVO(line, sources.get(line.getReceiptLineId())));
            }
            vo.setLines(lines);
        }
        return vo;
    }

    private String receiptNo(Long companyId, Long receiptId) {
        if (receiptId == null) {
            return null;
        }
        Map<String, Object> anchor = acceptanceMapper.selectReceiptAnchor(companyId, receiptId);
        return anchor == null ? null : str(anchor.get("receiptNo"));
    }

    private static StockInboundLineVO toLineVO(StockInboundLine line, AcceptanceLine source) {
        StockInboundLineVO vo = new StockInboundLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setInboundId(ValueFormats.id(line.getInboundId()));
        vo.setLineNo(line.getLineNo());
        vo.setReceiptLineId(ValueFormats.id(line.getReceiptLineId()));
        vo.setRequestLineId(ValueFormats.id(line.getRequestLineId()));
        vo.setItemId(ValueFormats.id(line.getItemId()));
        vo.setUnitCode(line.getUnitCode());
        vo.setStockUnitCode(line.getStockUnitCode());
        vo.setConversionFactor(ValueFormats.decimal(line.getConversionFactor()));
        vo.setLocationId(ValueFormats.id(line.getLocationId()));
        vo.setLotNo(line.getLotNo());
        vo.setInboundQty(ValueFormats.decimal(line.getInboundQty()));
        vo.setUnitCost(ValueFormats.decimal(line.getUnitCost()));
        vo.setAmount(ValueFormats.decimal(line.getAmount()));
        if (source != null) {
            vo.setItemCode(source.getItemCodeSnapshot());
            vo.setItemName(source.getItemNameSnapshot());
        }
        return vo;
    }

    private static BigDecimal total(List<AcceptanceLine> sources,
                                    List<StockInboundUpsertRequest.Line> requested) {
        if (requested == null || requested.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (AcceptanceLine source : sources) {
                sum = sum.add(nvl(source.getQualifiedQty()).subtract(nvl(source.getInventoryQty())));
            }
            return sum.max(BigDecimal.ZERO);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (StockInboundUpsertRequest.Line line : requested) {
            sum = sum.add(nvl(line.getInboundQty()));
        }
        return sum;
    }

    private static String statusText(String status) {
        if (StockInbound.STATUS_CONFIRMED.equals(status)) {
            return "过账";
        }
        if (StockInbound.STATUS_CANCELLED.equals(status)) {
            return "作废";
        }
        if (StockInbound.STATUS_REVERSED.equals(status)) {
            return "冲销";
        }
        return "存在";
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal asDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        return new BigDecimal(String.valueOf(value).trim());
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : Long.valueOf(text);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
