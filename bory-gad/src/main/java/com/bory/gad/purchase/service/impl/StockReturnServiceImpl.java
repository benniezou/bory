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
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockIssue;
import com.bory.gad.purchase.domain.StockIssueLine;
import com.bory.gad.purchase.domain.StockReturn;
import com.bory.gad.purchase.domain.StockReturnLine;
import com.bory.gad.purchase.dto.StockReturnLineInput;
import com.bory.gad.purchase.dto.StockReturnQuery;
import com.bory.gad.purchase.dto.StockReturnUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockIssueLineMapper;
import com.bory.gad.purchase.mapper.StockIssueMapper;
import com.bory.gad.purchase.mapper.StockReturnLineMapper;
import com.bory.gad.purchase.mapper.StockReturnMapper;
import com.bory.gad.purchase.service.StockReturnService;
import com.bory.gad.purchase.vo.StockReturnLineVO;
import com.bory.gad.purchase.vo.StockReturnVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 退库编排（GAD-02.2.3，仅 STOCK_RETURN）。
 *
 * <p>可退余额 = 原发放数量 − 历史已退 − SUBMITTED 在途（口径 2，服务端计算）；
 * 批次/仓位从原领用行只读带出（D05），不接受前端覆盖。
 * 检查人 ≠ 制单人/退用人、库存确认人 ≠ 制单人/退用人/检查人，均服务端校验。
 */
@Service
public class StockReturnServiceImpl implements StockReturnService {

    private static final String BIZ = StockReturnTxService.BIZ;

    private static final Set<String> QUALITY_CODES =
            new HashSet<>(Arrays.asList("GOOD", "DAMAGED", "OPENED", "OTHER"));

    private final StockReturnMapper returnMapper;

    private final StockReturnLineMapper returnLineMapper;

    private final StockIssueMapper issueMapper;

    private final StockIssueLineMapper issueLineMapper;

    private final ItemMapper itemMapper;

    private final StockReturnTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockReturnServiceImpl(StockReturnMapper returnMapper, StockReturnLineMapper returnLineMapper,
                                  StockIssueMapper issueMapper, StockIssueLineMapper issueLineMapper,
                                  ItemMapper itemMapper, StockReturnTxService txService,
                                  IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                                  BusinessNumberGenerator numberGenerator) {
        this.returnMapper = returnMapper;
        this.returnLineMapper = returnLineMapper;
        this.issueMapper = issueMapper;
        this.issueLineMapper = issueLineMapper;
        this.itemMapper = itemMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockReturnVO> page(StockReturnQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockReturn> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockReturn>lambdaQuery()
                .eq(StockReturn::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockReturn::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getReturnType()), StockReturn::getReturnType,
                        trim(query.getReturnType()))
                .eq(query.getIssueId() != null, StockReturn::getIssueId, query.getIssueId())
                .eq(query.getReturnerId() != null, StockReturn::getReturnerId, query.getReturnerId())
                .ge(query.getBeginDate() != null, StockReturn::getReturnDate, query.getBeginDate())
                .le(query.getEndDate() != null, StockReturn::getReturnDate, query.getEndDate())
                .orderByDesc(StockReturn::getCreatedAt)
                .orderByDesc(StockReturn::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockReturn::getReturnNo, kw).or().like(StockReturn::getReturnReason, kw));
        }
        IPage<StockReturn> source = returnMapper.selectPage(page, wrapper);
        Page<StockReturnVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        Map<Long, String> issueNos = loadIssueNos(companyId, source.getRecords());
        result.setRecords(source.getRecords().stream()
                .map(record -> toVO(record, issueNos.get(record.getIssueId()), null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockReturnVO detail(Long companyIdRaw, Long id) {
        Long companyId = requireCompany(companyIdRaw);
        StockReturn record = require(companyId, id);
        StockIssue issue = record.getIssueId() == null ? null
                : issueMapper.selectOne(Wrappers.<StockIssue>lambdaQuery()
                        .eq(StockIssue::getId, record.getIssueId())
                        .eq(StockIssue::getCompanyId, companyId)
                        .last("LIMIT 1"));
        return toVO(record, issue == null ? null : issue.getIssueNo(), listLines(id), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyIdRaw, Long id) {
        Long companyId = requireCompany(companyIdRaw);
        StockReturn record = require(companyId, id);
        return actionsOf(record, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockReturnUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getIssueId() == null) {
            throw new ServiceException("请选择原领用单");
        }
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockIssue issue = requireIssuedIssue(companyId, request.getIssueId());
        StockReturn record = new StockReturn();
        record.setCompanyId(companyId);
        record.setReturnNo(numberGenerator.next(StockReturnTxService.NUMBER_BIZ, null));
        record.setReturnDate(request.getReturnDate() == null ? LocalDateTime.now() : request.getReturnDate());
        record.setIssueId(issue.getId());
        record.setReturnerId(request.getReturnerId() == null ? operator.getOperatorId()
                : request.getReturnerId());
        record.setReturnReason(requireText(request.getReturnReason(), "退库原因", 500));
        // 本线固定 STOCK_RETURN；ACCEPTANCE_RETURN 属到货验收线，服务端不可被前端覆盖
        record.setReturnType(StockReturn.TYPE_STOCK_RETURN);
        record.setStatus(StockReturn.STATUS_DRAFT);
        record.setRemark(trimToNull(request.getRemark(), 500));
        List<StockReturnLine> lines = buildLines(companyId, issue.getId(), null, request.getLines());
        return String.valueOf(txService.create(record, lines, operator, key, fingerprint, "CREATE"));
    }

    @Override
    public void update(StockReturnUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, request.getId());
        if (!StockReturn.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿退库单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReturn patch = new StockReturn();
        patch.setId(current.getId());
        patch.setReturnDate(request.getReturnDate() == null ? current.getReturnDate() : request.getReturnDate());
        patch.setReturnerId(request.getReturnerId() != null ? request.getReturnerId() : current.getReturnerId());
        patch.setReturnReason(requireText(request.getReturnReason(), "退库原因", 500));
        patch.setRemark(trimToNull(request.getRemark(), 500));
        List<StockReturnLine> lines = buildLines(companyId, current.getIssueId(), current.getId(),
                request.getLines());
        txService.update(companyId, patch, lines, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, id);
        if (!StockReturn.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿退库单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("SUBMIT", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        // 提交时点复核可退余额（口径 2：排除本单在途占用）
        for (StockReturnLine line : listLines(id)) {
            assertReturnable(companyId, line, current.getId());
        }
        StockReturn patch = new StockReturn();
        patch.setStatus(StockReturn.STATUS_SUBMITTED);
        patch.setReturnNo(current.getReturnNo());
        txService.transition(companyId, id, StockReturn.STATUS_DRAFT, patch, SupplyActions.SUBMIT,
                null, null, null, operator, key, fingerprint);
    }

    /** 入库检查：只写检查段（合格/拒收数量、质量状况）；ACCEPTED/PARTIAL 等待库存确认，全拒收直接终态。 */
    @Override
    public void review(Long companyIdRaw, Long id, List<StockReturnLineInput> inputs, String comment,
                       String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, id);
        if (!StockReturn.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的退库单可执行入库检查，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getReturnerId(), operator.getOperatorId())) {
            throw new ServiceException("入库检查人不能是退库单制单人或退用人本人");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REVIEW", str(companyId), str(id),
                comment == null ? "" : comment.trim(),
                inputs == null ? "" : inputs.stream()
                        .map(in -> str(in.getId()) + ":" + in.getAcceptedQty() + ":" + in.getRejectedQty()
                                + ":" + trim(in.getQualityCondition()))
                        .collect(Collectors.joining("|"))));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请填写每行的检查结果（合格/拒收数量与质量状况）");
        }
        Map<Long, StockReturnLine> lineMap = listLines(id).stream()
                .collect(Collectors.toMap(StockReturnLine::getId, line -> line));
        List<StockReturnLine> linePatches = new ArrayList<>();
        BigDecimal totalReturned = BigDecimal.ZERO;
        BigDecimal totalAccepted = BigDecimal.ZERO;
        Set<Long> seen = new HashSet<>();
        for (StockReturnLineInput input : inputs) {
            StockReturnLine line = lineMap.get(input.getId());
            if (line == null || !seen.add(line.getId())) {
                throw new ServiceException("检查明细行不存在或重复：" + str(input.getId()));
            }
            BigDecimal accepted = requireNotNegative(input.getAcceptedQty(), "合格数量");
            BigDecimal rejected = requireNotNegative(input.getRejectedQty(), "拒收数量");
            if (accepted.add(rejected).compareTo(line.getReturnedQty()) > 0) {
                throw new ServiceException("第 " + line.getLineNo() + " 行合格+拒收超过申请退回数量 "
                        + line.getReturnedQty().toPlainString());
            }
            String quality = requireText(input.getQualityCondition(), "质量状况", 16);
            if (!QUALITY_CODES.contains(quality)) {
                throw new ServiceException("质量状况仅支持 GOOD/DAMAGED/OPENED/OTHER");
            }
            StockReturnLine patch = new StockReturnLine();
            patch.setId(line.getId());
            patch.setAcceptedQty(accepted);
            patch.setRejectedQty(rejected);
            patch.setQualityCondition(accepted.compareTo(BigDecimal.ZERO) > 0 ? quality
                    : StockReturnLine.QUALITY_DAMAGED);
            patch.setRemark(trimToNull(input.getRemark(), 300));
            linePatches.add(patch);
            line.setAcceptedQty(patch.getAcceptedQty());
            line.setRejectedQty(patch.getRejectedQty());
            line.setQualityCondition(patch.getQualityCondition());
            totalReturned = totalReturned.add(line.getReturnedQty());
            totalAccepted = totalAccepted.add(accepted);
        }
        if (linePatches.size() != lineMap.size()) {
            throw new ServiceException("请对全部 " + lineMap.size() + " 行给出检查结论");
        }
        String reviewTo;
        String toStatus;
        if (totalAccepted.compareTo(BigDecimal.ZERO) == 0) {
            reviewTo = StockReturn.REVIEW_REJECTED;
            toStatus = StockReturn.STATUS_REJECTED;
        } else if (totalAccepted.compareTo(totalReturned) >= 0) {
            reviewTo = StockReturn.REVIEW_ACCEPTED;
            toStatus = StockReturn.STATUS_SUBMITTED;
        } else {
            reviewTo = StockReturn.REVIEW_PARTIAL;
            toStatus = StockReturn.STATUS_SUBMITTED;
        }
        String opinion = trimToNull(comment, 500);
        StockReturn patch = new StockReturn();
        patch.setStatus(toStatus);
        patch.setReviewResult(reviewTo);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(opinion);
        txService.review(companyId, current, linePatches, patch, toStatus, reviewTo, opinion,
                operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, id);
        if (!StockReturn.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交（检查完成）的退库单可确认过账，当前状态：" + current.getStatus());
        }
        if (!StockReturn.REVIEW_ACCEPTED.equals(current.getReviewResult())
                && !StockReturn.REVIEW_PARTIAL.equals(current.getReviewResult())) {
            throw new ServiceException("入库检查结论未完成或已拒收，不能确认过账");
        }
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getReturnerId(), operator.getOperatorId())
                || Objects.equals(current.getReviewerId(), operator.getOperatorId())) {
            throw new ServiceException("库存确认人不能是制单人、退用人或检查人本人，请由其他库管员确认");
        }
        String fingerprint = fingerprint("CONFIRM", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<StockReturnLine> lines = listLines(id);
        boolean anyPosting = lines.stream().anyMatch(line -> line.getAcceptedQty() != null
                && line.getAcceptedQty().compareTo(BigDecimal.ZERO) > 0
                && !StockReturnLine.QUALITY_DAMAGED.equals(line.getQualityCondition()));
        if (!anyPosting) {
            throw new ServiceException("合格数量均为 0 或全部破损，无需过账，请改用驳回/报废流程");
        }
        txService.confirmPosting(companyId, current, lines, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, id);
        if (!StockReturn.STATUS_DRAFT.equals(current.getStatus())
                && !StockReturn.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("已确认或已终态的退库单不能取消，当前状态：" + current.getStatus());
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockReturn patch = new StockReturn();
        patch.setStatus(StockReturn.STATUS_CANCELLED);
        patch.setReturnNo(current.getReturnNo());
        patch.setRemark(text);
        txService.transition(companyId, id, current.getStatus(), patch, SupplyActions.CANCEL,
                null, null, text, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockReturn current = require(companyId, id);
        if (!StockReturn.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿退库单可删除；已提交的请改用取消");
        }
        String fingerprint = fingerprint("REMOVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.remove(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private StockIssue requireIssuedIssue(Long companyId, Long issueId) {
        if (issueMapper.countIssuedSource(companyId, issueId) == 0) {
            throw new ServiceException("仅已发放（ISSUED）的领用单可发起退库");
        }
        StockIssue issue = issueMapper.selectOne(Wrappers.<StockIssue>lambdaQuery()
                .eq(StockIssue::getId, issueId)
                .eq(StockIssue::getCompanyId, companyId)
                .last("LIMIT 1"));
        return issue;
    }

    /** 明细构建：批次/仓位/单位从原领用行只读带出（D05），并校验可退余额。 */
    private List<StockReturnLine> buildLines(Long companyId, Long issueId, Long excludeReturnId,
                                             List<StockReturnLineInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少填写一行退库明细");
        }
        if (inputs.size() > 100) {
            throw new ServiceException("退库明细最多 100 行");
        }
        List<StockReturnLine> lines = new ArrayList<>(inputs.size());
        int no = 1;
        for (StockReturnLineInput input : inputs) {
            if (input == null || input.getIssueLineId() == null) {
                throw new ServiceException("第 " + no + " 行缺少原领用明细");
            }
            BigDecimal qty = input.getReturnedQty();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + no + " 行退回数量必须大于 0");
            }
            StockIssueLine source = issueLineMapper.selectOne(Wrappers.<StockIssueLine>lambdaQuery()
                    .eq(StockIssueLine::getId, input.getIssueLineId())
                    .eq(StockIssueLine::getIssueId, issueId)
                    .last("LIMIT 1"));
            if (source == null) {
                throw new ServiceException("原领用明细不存在或不属于所选领用单（行 " + no + "）");
            }
            if (!StockIssueLine.LINE_ISSUED.equals(source.getLineStatus())
                    && !StockIssueLine.LINE_PARTIAL.equals(source.getLineStatus())) {
                throw new ServiceException("第 " + no + " 行原领用明细未发放，不能退库");
            }
            StockReturnLine line = new StockReturnLine();
            line.setLineNo(no);
            line.setIssueLineId(source.getId());
            line.setItemId(source.getItemId());
            line.setLocationId(source.getLocationId());
            line.setLotNo(source.getLotNo());
            line.setUnitCode(source.getUnitCode());
            line.setReturnedQty(qty);
            line.setRemark(trimToNull(input.getRemark(), 300));
            assertReturnableValue(companyId, source, qty, excludeReturnId, no);
            lines.add(line);
            no++;
        }
        return lines;
    }

    private void assertReturnable(Long companyId, StockReturnLine line, Long excludeReturnId) {
        BigDecimal returnable = issueLineMapper.selectReturnableQty(companyId, line.getIssueLineId(),
                excludeReturnId);
        if (returnable == null || line.getReturnedQty().compareTo(returnable) > 0) {
            throw new ServiceException("第 " + line.getLineNo() + " 行超出可退余额 "
                    + (returnable == null ? "0" : returnable.toPlainString())
                    + "（在途退库已占用），请刷新后调整");
        }
    }

    private void assertReturnableValue(Long companyId, StockIssueLine source, BigDecimal qty,
                                       Long excludeReturnId, int lineNo) {
        BigDecimal returnable = issueLineMapper.selectReturnableQty(companyId, source.getId(), excludeReturnId);
        if (returnable == null || qty.compareTo(returnable) > 0) {
            throw new ServiceException("第 " + lineNo + " 行超出可退余额 "
                    + (returnable == null ? "0" : returnable.toPlainString()) + "（含在途退库占用）");
        }
    }

    private List<StockReturnLine> listLines(Long returnId) {
        return returnLineMapper.selectList(Wrappers.<StockReturnLine>lambdaQuery()
                .eq(StockReturnLine::getReturnId, returnId)
                .orderByAsc(StockReturnLine::getLineNo));
    }

    private Map<Long, String> loadIssueNos(Long companyId, List<StockReturn> records) {
        Set<Long> ids = records.stream().map(StockReturn::getIssueId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return issueMapper.selectList(Wrappers.<StockIssue>lambdaQuery()
                        .eq(StockIssue::getCompanyId, companyId)
                        .in(StockIssue::getId, ids))
                .stream().filter(i -> i.getIssueNo() != null)
                .collect(Collectors.toMap(StockIssue::getId, StockIssue::getIssueNo, (a, b) -> a));
    }

    private List<String> actionsOf(StockReturn record, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        boolean stakeholder = Objects.equals(record.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(record.getReturnerId(), operator.getOperatorId());
        String status = record.getStatus();
        if (StockReturn.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT,
                    SupplyActions.CANCEL, SupplyActions.REMOVE));
        } else if (StockReturn.STATUS_SUBMITTED.equals(status)) {
            if (!stakeholder) {
                actions.add(SupplyActions.REVIEW);
            }
            boolean reviewDone = StockReturn.REVIEW_ACCEPTED.equals(record.getReviewResult())
                    || StockReturn.REVIEW_PARTIAL.equals(record.getReviewResult());
            if (reviewDone && !stakeholder
                    && !Objects.equals(record.getReviewerId(), operator.getOperatorId())) {
                actions.add(SupplyActions.CONFIRM);
            }
            actions.add(SupplyActions.CANCEL);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockReturnVO toVO(StockReturn record, String issueNo, List<StockReturnLine> lines,
                               OperatorContext operator) {
        StockReturnVO vo = new StockReturnVO();
        vo.setId(String.valueOf(record.getId()));
        vo.setCompanyId(String.valueOf(record.getCompanyId()));
        vo.setReturnNo(record.getReturnNo());
        vo.setReturnDate(dateTime(record.getReturnDate()));
        vo.setIssueId(id(record.getIssueId()));
        vo.setIssueNo(issueNo);
        vo.setReturnerId(id(record.getReturnerId()));
        vo.setReturnReason(record.getReturnReason());
        vo.setReturnType(record.getReturnType());
        vo.setAcceptanceLineId(id(record.getAcceptanceLineId()));
        vo.setReviewResult(record.getReviewResult());
        vo.setReviewComment(record.getReviewComment());
        vo.setReviewerId(id(record.getReviewerId()));
        vo.setReviewedAt(dateTime(record.getReviewedAt()));
        vo.setStatus(record.getStatus());
        vo.setConfirmedBy(id(record.getConfirmedBy()));
        vo.setConfirmedAt(dateTime(record.getConfirmedAt()));
        vo.setRemark(record.getRemark());
        vo.setCreatedBy(id(record.getCreatedBy()));
        vo.setCreatedAt(dateTime(record.getCreatedAt()));
        vo.setAvailableActions(actionsOf(record, operator));
        if (lines != null) {
            Map<Long, Item> items = loadItems(lines);
            vo.setLines(lines.stream().map(line -> toLineVO(line, items)).collect(Collectors.toList()));
        }
        return vo;
    }

    private Map<Long, Item> loadItems(List<StockReturnLine> lines) {
        Set<Long> ids = lines.stream().map(StockReturnLine::getItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return itemMapper.selectList(Wrappers.<Item>lambdaQuery()
                        .select(Item::getId, Item::getItemCode, Item::getItemName)
                        .in(Item::getId, ids))
                .stream().collect(Collectors.toMap(Item::getId, item -> item, (a, b) -> a));
    }

    private StockReturnLineVO toLineVO(StockReturnLine line, Map<Long, Item> items) {
        StockReturnLineVO vo = new StockReturnLineVO();
        vo.setId(String.valueOf(line.getId()));
        vo.setReturnId(id(line.getReturnId()));
        vo.setLineNo(line.getLineNo());
        vo.setIssueLineId(id(line.getIssueLineId()));
        vo.setItemId(id(line.getItemId()));
        Item item = items.get(line.getItemId());
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(line.getLocationId()));
        vo.setLotNo(line.getLotNo());
        vo.setUnitCode(line.getUnitCode());
        vo.setReturnedQty(decimal(line.getReturnedQty()));
        vo.setAcceptedQty(decimal(line.getAcceptedQty()));
        vo.setRejectedQty(decimal(line.getRejectedQty()));
        vo.setQualityCondition(line.getQualityCondition());
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(dateTime(line.getCreatedAt()));
        return vo;
    }

    private StockReturn require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少退库单ID");
        }
        StockReturn current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("退库单不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, StockReturnUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getReturnDate()), str(request.getIssueId()),
                    str(request.getReturnerId()), trim(request.getReturnReason())));
            if (request.getLines() != null) {
                for (StockReturnLineInput line : request.getLines()) {
                    parts.addAll(Arrays.asList(str(line.getIssueLineId()),
                            String.valueOf(line.getReturnedQty())));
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

    private static BigDecimal requireNotNegative(BigDecimal value, String label) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为空且不能为负数");
        }
        return value;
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
