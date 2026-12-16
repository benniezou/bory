package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockTransfer;
import com.bory.gad.purchase.domain.StockTransferLine;
import com.bory.gad.purchase.dto.StockTransferLineInput;
import com.bory.gad.purchase.dto.StockTransferQuery;
import com.bory.gad.purchase.dto.StockTransferReceiveRequest;
import com.bory.gad.purchase.dto.StockTransferUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockTransferLineMapper;
import com.bory.gad.purchase.mapper.StockTransferMapper;
import com.bory.gad.purchase.service.StockTransferService;
import com.bory.gad.purchase.vo.StockTransferLineVO;
import com.bory.gad.purchase.vo.StockTransferVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 库存调拨编排（GAD-02.2.4 冻结口径）。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED/REJECTED → IN_TRANSIT（发运扣调出仓）
 * → COMPLETED（收齐，支持分批接收回补调入仓）；开环任何未发运状态可取消，COMPLETED 可冲销为 REVERSED。
 */
@Service
public class StockTransferServiceImpl implements StockTransferService {

    private static final String BIZ = StockTransferTxService.BIZ;

    private final StockTransferTxService txService;

    private final StockTransferMapper transferMapper;

    private final StockTransferLineMapper lineMapper;

    private final ItemMapper itemMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockTransferServiceImpl(StockTransferTxService txService, StockTransferMapper transferMapper,
                                    StockTransferLineMapper lineMapper, ItemMapper itemMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver,
                                    BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.transferMapper = transferMapper;
        this.lineMapper = lineMapper;
        this.itemMapper = itemMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockTransferVO> page(StockTransferQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockTransfer> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockTransfer>lambdaQuery()
                .eq(StockTransfer::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockTransfer::getStatus, trim(query.getStatus()))
                .eq(query.getSourceLocationId() != null, StockTransfer::getSourceLocationId, query.getSourceLocationId())
                .eq(query.getTargetLocationId() != null, StockTransfer::getTargetLocationId, query.getTargetLocationId())
                .eq(query.getApplicantId() != null, StockTransfer::getApplicantId, query.getApplicantId())
                .ge(query.getBeginDate() != null, StockTransfer::getTransferDate, query.getBeginDate())
                .le(query.getEndDate() != null, StockTransfer::getTransferDate, query.getEndDate())
                .orderByDesc(StockTransfer::getCreatedAt)
                .orderByDesc(StockTransfer::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockTransfer::getTransferNo, kw).or()
                    .like(StockTransfer::getTransferReason, kw));
        }
        IPage<StockTransfer> source = transferMapper.selectPage(page, wrapper);
        Page<StockTransferVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(transfer -> toVO(transfer, null, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockTransferVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockTransfer transfer = require(company, id);
        List<StockTransferLine> lines = listLines(id);
        Map<Long, Item> items = loadItems(lines);
        return toVO(transfer, lines, items, OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockTransfer transfer = require(company, id);
        return actionsOf(transfer, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockTransferUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockTransfer transfer = new StockTransfer();
        applyHeader(transfer, request, companyId, operator);
        transfer.setTransferNo(numberGenerator.next(StockTransferTxService.NUMBER_BIZ, null));
        transfer.setStatus(StockTransfer.STATUS_DRAFT);
        List<StockTransferLine> lines = buildLines(companyId, request.getLines());
        return String.valueOf(txService.create(transfer, lines, operator, key, fingerprint, "CREATE"));
    }

    @Override
    public void update(StockTransferUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, request.getId());
        if (!StockTransfer.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿调拨单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockTransfer patch = new StockTransfer();
        applyHeader(patch, request, companyId, operator);
        patch.setId(current.getId());
        patch.setTransferNo(current.getTransferNo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, patch, buildLines(companyId, request.getLines()),
                operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿调拨单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("SUBMIT", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (listLines(id).isEmpty()) {
            throw new ServiceException("调拨明细为空，不能提交");
        }
        StockTransfer patch = new StockTransfer();
        patch.setStatus(StockTransfer.STATUS_SUBMITTED);
        patch.setTransferNo(current.getTransferNo());
        patch.setSubmittedAt(LocalDateTime.now());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockTransfer.STATUS_DRAFT, patch, SupplyActions.SUBMIT,
                null, null, null, operator, key, fingerprint);
    }

    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的调拨单可审批，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "审批");
        String fingerprint = fingerprint("APPROVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockTransfer patch = new StockTransfer();
        patch.setStatus(StockTransfer.STATUS_APPROVED);
        patch.setTransferNo(current.getTransferNo());
        patch.setReviewResult(StockTransfer.REVIEW_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(trimToNull(comment, 500));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockTransfer.STATUS_SUBMITTED, patch, SupplyActions.CONFIRM,
                current.getReviewResult(), StockTransfer.REVIEW_APPROVED, trimToNull(comment, 500),
                operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的调拨单可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "驳回");
        String text = requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockTransfer patch = new StockTransfer();
        patch.setStatus(StockTransfer.STATUS_REJECTED);
        patch.setTransferNo(current.getTransferNo());
        patch.setReviewResult(StockTransfer.REVIEW_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(text);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockTransfer.STATUS_SUBMITTED, patch, SupplyActions.REJECT,
                current.getReviewResult(), StockTransfer.REVIEW_REJECTED, text, operator, key, fingerprint);
    }

    /** 发运：发运人 ≠ 申请人/制单人/审核人；扣调出仓可用并落 TRANSFER_OUT 流水。 */
    @Override
    public void ship(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审批通过的调拨单可发运，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())
                || Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getReviewerId(), operator.getOperatorId())) {
            throw new ServiceException("发运人不能是申请人、制单人或审核人本人，请由其他仓管员执行");
        }
        String fingerprint = fingerprint("SHIP", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<StockTransferLine> lines = listLines(id);
        if (lines.isEmpty()) {
            throw new ServiceException("调拨明细为空，不能发运");
        }
        txService.ship(companyId, current, lines, operator, key, fingerprint);
    }

    /** 接收：接收人 ≠ 申请人/制单人/审核人/发运人；支持分批接收，收齐后单据完成。 */
    @Override
    public void receive(Long companyIdRaw, Long id, StockTransferReceiveRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_IN_TRANSIT.equals(current.getStatus())) {
            throw new ServiceException("仅运输中的调拨单可接收，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())
                || Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getReviewerId(), operator.getOperatorId())
                || Objects.equals(current.getShippedBy(), operator.getOperatorId())) {
            throw new ServiceException("接收人不能是申请人、制单人、审核人或发运人本人，请由其他仓管员执行");
        }
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new ServiceException("请至少填写一行接收明细");
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, "RECEIVE", str(companyId), str(id)));
        for (var item : request.getItems()) {
            parts.add(item == null ? "" : str(item.getLineId()));
            parts.add(item == null ? "" : str(item.getReceivedQty()));
        }
        String fingerprint = RequestFingerprint.of(parts);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.receive(companyId, current, listLines(id), request.getItems(), operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        String status = current.getStatus();
        if (!StockTransfer.STATUS_DRAFT.equals(status) && !StockTransfer.STATUS_SUBMITTED.equals(status)
                && !StockTransfer.STATUS_APPROVED.equals(status) && !StockTransfer.STATUS_REJECTED.equals(status)) {
            throw new ServiceException("已发运或已完成的调拨单不能取消，请走冲销；当前状态：" + status);
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockTransfer patch = new StockTransfer();
        patch.setStatus(StockTransfer.STATUS_CANCELLED);
        patch.setTransferNo(current.getTransferNo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, status, patch, SupplyActions.CANCEL,
                null, null, text, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockTransfer current = require(companyId, id);
        if (!StockTransfer.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿调拨单可删除；已提交的请改用取消");
        }
        String fingerprint = fingerprint("REMOVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.remove(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void assertNotSelfReview(StockTransfer current, OperatorContext operator, String action) {
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("不能由申请人/制单人本人" + action + "，请交由他人处理");
        }
    }

    private void applyHeader(StockTransfer transfer, StockTransferUpsertRequest request, Long companyId,
                             OperatorContext operator) {
        if (request.getSourceLocationId() == null || request.getTargetLocationId() == null) {
            throw new ServiceException("调出仓位和调入仓位不能为空");
        }
        if (Objects.equals(request.getSourceLocationId(), request.getTargetLocationId())) {
            throw new ServiceException("调出仓位与调入仓位不能相同");
        }
        transfer.setCompanyId(companyId);
        transfer.setTransferDate(request.getTransferDate() == null ? LocalDateTime.now() : request.getTransferDate());
        transfer.setSourceLocationId(request.getSourceLocationId());
        transfer.setTargetLocationId(request.getTargetLocationId());
        transfer.setApplicantId(request.getApplicantId() != null ? request.getApplicantId()
                : operator.getOperatorId());
        transfer.setTransferReason(requireText(request.getTransferReason(), "调拨原因", 500));
        transfer.setRemark(trimToNull(request.getRemark(), 500));
    }

    private List<StockTransferLine> buildLines(Long companyId, List<StockTransferLineInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少填写一行调拨明细");
        }
        if (inputs.size() > 100) {
            throw new ServiceException("调拨明细最多 100 行");
        }
        List<StockTransferLine> lines = new ArrayList<>(inputs.size());
        int no = 1;
        for (StockTransferLineInput input : inputs) {
            if (input == null || input.getItemId() == null) {
                throw new ServiceException("第 " + no + " 行缺少物品");
            }
            if (input.getTransferQty() == null || input.getTransferQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + no + " 行调拨数量必须大于 0");
            }
            Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                    .eq(Item::getId, input.getItemId())
                    .eq(Item::getCompanyId, companyId)
                    .last("LIMIT 1"));
            if (item == null) {
                throw new ServiceException("物品不存在或无权访问（行 " + no + "）");
            }
            if (!ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 非生效状态，不能调拨");
            }
            if (!Integer.valueOf(1).equals(item.getInventoryControl())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 未纳入库存管理，不能调拨");
            }
            StockTransferLine line = new StockTransferLine();
            line.setLineNo(no++);
            line.setItemId(item.getId());
            line.setLotNo(normalizeLot(input.getLotNo()));
            line.setUnitCode(item.getUnitCode());
            line.setTransferQty(input.getTransferQty());
            line.setShippedQty(BigDecimal.ZERO);
            line.setReceivedQty(BigDecimal.ZERO);
            line.setLineStatus(StockTransferLine.LINE_PENDING);
            line.setRemark(trimToNull(input.getRemark(), 300));
            lines.add(line);
        }
        return lines;
    }

    private List<StockTransferLine> listLines(Long transferId) {
        return lineMapper.selectList(Wrappers.<StockTransferLine>lambdaQuery()
                .eq(StockTransferLine::getTransferId, transferId)
                .orderByAsc(StockTransferLine::getLineNo));
    }

    private Map<Long, Item> loadItems(List<StockTransferLine> lines) {
        Map<Long, Item> items = new HashMap<>();
        if (lines == null || lines.isEmpty()) {
            return items;
        }
        List<Long> ids = lines.stream().map(StockTransferLine::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private List<String> actionsOf(StockTransfer transfer, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        Long operatorId = operator.getOperatorId();
        boolean self = Objects.equals(transfer.getCreatedBy(), operatorId)
                || Objects.equals(transfer.getApplicantId(), operatorId);
        String status = transfer.getStatus();
        if (StockTransfer.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT,
                    SupplyActions.CANCEL, SupplyActions.REMOVE));
        } else if (StockTransfer.STATUS_SUBMITTED.equals(status)) {
            if (!self) {
                actions.addAll(Arrays.asList(SupplyActions.CONFIRM, SupplyActions.REJECT));
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockTransfer.STATUS_APPROVED.equals(status)) {
            if (!self && !Objects.equals(transfer.getReviewerId(), operatorId)) {
                actions.add(SupplyActions.SHIP);
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockTransfer.STATUS_REJECTED.equals(status)) {
            actions.add(SupplyActions.CANCEL);
        } else if (StockTransfer.STATUS_IN_TRANSIT.equals(status)) {
            if (!self && !Objects.equals(transfer.getReviewerId(), operatorId)
                    && !Objects.equals(transfer.getShippedBy(), operatorId)) {
                actions.add(SupplyActions.RECEIVE);
            }
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockTransferVO toVO(StockTransfer transfer, List<StockTransferLine> lines,
                                 Map<Long, Item> items, OperatorContext operator) {
        StockTransferVO vo = new StockTransferVO();
        vo.setId(String.valueOf(transfer.getId()));
        vo.setCompanyId(String.valueOf(transfer.getCompanyId()));
        vo.setTransferNo(transfer.getTransferNo());
        vo.setTransferDate(dateTime(transfer.getTransferDate()));
        vo.setSourceLocationId(id(transfer.getSourceLocationId()));
        vo.setTargetLocationId(id(transfer.getTargetLocationId()));
        vo.setApplicantId(id(transfer.getApplicantId()));
        vo.setTransferReason(transfer.getTransferReason());
        vo.setStatus(transfer.getStatus());
        vo.setSubmittedAt(dateTime(transfer.getSubmittedAt()));
        vo.setReviewerId(id(transfer.getReviewerId()));
        vo.setReviewedAt(dateTime(transfer.getReviewedAt()));
        vo.setReviewResult(transfer.getReviewResult());
        vo.setReviewComment(transfer.getReviewComment());
        vo.setShippedBy(id(transfer.getShippedBy()));
        vo.setShippedAt(dateTime(transfer.getShippedAt()));
        vo.setReceivedBy(id(transfer.getReceivedBy()));
        vo.setReceivedAt(dateTime(transfer.getReceivedAt()));
        vo.setRemark(transfer.getRemark());
        vo.setCreatedBy(id(transfer.getCreatedBy()));
        vo.setCreatedAt(dateTime(transfer.getCreatedAt()));
        vo.setUpdatedBy(id(transfer.getUpdatedBy()));
        vo.setUpdatedAt(dateTime(transfer.getUpdatedAt()));
        vo.setAvailableActions(actionsOf(transfer, operator));
        if (lines != null) {
            vo.setLines(lines.stream().map(line -> toLineVO(line, items == null ? null : items.get(line.getItemId())))
                    .collect(Collectors.toList()));
        }
        return vo;
    }

    private StockTransferLineVO toLineVO(StockTransferLine line, Item item) {
        StockTransferLineVO vo = new StockTransferLineVO();
        vo.setId(String.valueOf(line.getId()));
        vo.setTransferId(id(line.getTransferId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemId(id(line.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLotNo(line.getLotNo());
        vo.setUnitCode(line.getUnitCode());
        vo.setTransferQty(decimal(line.getTransferQty()));
        vo.setShippedQty(decimal(line.getShippedQty()));
        vo.setReceivedQty(decimal(line.getReceivedQty()));
        vo.setUnitCost(decimal(line.getUnitCost()));
        vo.setLineStatus(line.getLineStatus());
        vo.setRemark(line.getRemark());
        return vo;
    }

    private StockTransfer require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少调拨单ID");
        }
        StockTransfer current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("调拨单不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, StockTransferUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getTransferDate()), str(request.getSourceLocationId()),
                    str(request.getTargetLocationId()), str(request.getApplicantId()),
                    trim(request.getTransferReason()), trim(request.getRemark())));
            if (request.getLines() != null) {
                for (StockTransferLineInput line : request.getLines()) {
                    parts.addAll(Arrays.asList(line == null ? "" : str(line.getItemId()),
                            line == null ? "" : trim(line.getLotNo()),
                            line == null ? "" : str(line.getTransferQty())));
                }
            }
        }
        return RequestFingerprint.of(parts);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String normalizeLot(String lotNo) {
        if (lotNo == null || lotNo.trim().isEmpty()) {
            return "";
        }
        String trimmed = lotNo.trim();
        if (trimmed.length() > 64) {
            throw new ServiceException("批次号超长，最多 64 字符");
        }
        return trimmed;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }
}
