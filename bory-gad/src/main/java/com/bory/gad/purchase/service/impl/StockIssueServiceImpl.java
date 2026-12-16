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
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockIssue;
import com.bory.gad.purchase.domain.StockIssueLine;
import com.bory.gad.purchase.dto.StockIssueLineInput;
import com.bory.gad.purchase.dto.StockIssueQuery;
import com.bory.gad.purchase.dto.StockIssueUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockIssueLineMapper;
import com.bory.gad.purchase.mapper.StockIssueMapper;
import com.bory.gad.purchase.service.StockIssueService;
import com.bory.gad.purchase.vo.StockIssueLineVO;
import com.bory.gad.purchase.vo.StockIssueVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 领用出库编排（GAD-02.2.2 冻结口径）。
 *
 * <p>状态机对齐库列：status DRAFT → SUBMITTED → APPROVED → ISSUED（+REJECTED/CANCELLED），
 * review_result 为审核维度。发放即过账（库表无发放/签收分离载体，见交付报告）；
 * ISSUED 不可取消（ISSUE-X07），退回走退库单。
 */
@Service
public class StockIssueServiceImpl implements StockIssueService {

    private static final String BIZ = StockIssueTxService.BIZ;

    private static final List<String> ISSUE_TYPES = Arrays.asList("ROUTINE", "PROJECT", "TEMP");

    private final StockIssueMapper issueMapper;

    private final StockIssueLineMapper lineMapper;

    private final ItemMapper itemMapper;

    private final StockIssueTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockIssueServiceImpl(StockIssueMapper issueMapper, StockIssueLineMapper lineMapper,
                                 ItemMapper itemMapper, StockIssueTxService txService,
                                 IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                                 BusinessNumberGenerator numberGenerator) {
        this.issueMapper = issueMapper;
        this.lineMapper = lineMapper;
        this.itemMapper = itemMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockIssueVO> page(StockIssueQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockIssue> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockIssue>lambdaQuery()
                .eq(StockIssue::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockIssue::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getIssueType()), StockIssue::getIssueType, trim(query.getIssueType()))
                .eq(query.getApplicantId() != null, StockIssue::getApplicantId, query.getApplicantId())
                .eq(query.getRecipientId() != null, StockIssue::getRecipientId, query.getRecipientId())
                .ge(query.getBeginDate() != null, StockIssue::getIssueDate, query.getBeginDate())
                .le(query.getEndDate() != null, StockIssue::getIssueDate, query.getEndDate())
                .orderByDesc(StockIssue::getCreatedAt)
                .orderByDesc(StockIssue::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockIssue::getIssueNo, kw).or().like(StockIssue::getPurpose, kw));
        }
        IPage<StockIssue> source = issueMapper.selectPage(page, wrapper);
        Page<StockIssueVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(issue -> toVO(issue, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockIssueVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockIssue issue = require(company, id);
        return toVO(issue, listLines(company, id), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockIssue issue = require(company, id);
        return actionsOf(issue, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockIssueUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockIssue issue = new StockIssue();
        applyHeader(issue, request, companyId);
        issue.setIssueNo(numberGenerator.next(StockIssueTxService.NUMBER_BIZ, null));
        issue.setStatus(StockIssue.STATUS_DRAFT);
        List<StockIssueLine> lines = buildLines(companyId, request.getLines());
        return String.valueOf(txService.create(issue, lines, operator, key, fingerprint, "CREATE"));
    }

    @Override
    public void update(StockIssueUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, request.getId());
        if (!StockIssue.STATUS_DRAFT.equals(current.getStatus())
                && !StockIssue.STATUS_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("仅草稿或已驳回的领用单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockIssue patch = new StockIssue();
        applyHeader(patch, request, companyId);
        patch.setId(current.getId());
        // 已驳回修改视为回到草稿，重走审核
        patch.setStatus(StockIssue.STATUS_DRAFT);
        patch.setReviewResult(null);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, patch, current.getStatus(), buildLines(companyId, request.getLines()),
                operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        assertEditable(current);
        String fingerprint = fingerprint("SUBMIT", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (lineMapper.selectCount(Wrappers.<StockIssueLine>lambdaQuery()
                .eq(StockIssueLine::getIssueId, id)) == 0) {
            throw new ServiceException("领用明细为空，不能提交");
        }
        StockIssue patch = new StockIssue();
        patch.setStatus(StockIssue.STATUS_SUBMITTED);
        patch.setIssueNo(current.getIssueNo());
        patch.setSubmittedBy(operator.getOperatorId());
        patch.setSubmittedAt(LocalDateTime.now());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, current.getStatus(), patch, SupplyActions.SUBMIT,
                null, null, null, operator, key, fingerprint);
    }

    /** 审批通过（F 自审禁止：审核人不得是提交人/制单人）。 */
    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        if (!StockIssue.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的领用单可审批，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "审批");
        String fingerprint = fingerprint("APPROVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockIssue patch = new StockIssue();
        patch.setStatus(StockIssue.STATUS_APPROVED);
        patch.setIssueNo(current.getIssueNo());
        patch.setReviewResult(StockIssue.REVIEW_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(trimToNull(comment, 500));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockIssue.STATUS_SUBMITTED, patch, SupplyActions.CONFIRM,
                current.getReviewResult(), StockIssue.REVIEW_APPROVED, trimToNull(comment, 500),
                operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        if (!StockIssue.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的领用单可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "驳回");
        String text = requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockIssue patch = new StockIssue();
        patch.setStatus(StockIssue.STATUS_REJECTED);
        patch.setIssueNo(current.getIssueNo());
        patch.setReviewResult(StockIssue.REVIEW_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(text);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockIssue.STATUS_SUBMITTED, patch, SupplyActions.REJECT,
                current.getReviewResult(), StockIssue.REVIEW_REJECTED, text, operator, key, fingerprint);
    }

    /** 发放过账（确认人 ≠ 提交人）：同事务完成余额扣减 + 每行流水 + 行回写 + 留痕。 */
    @Override
    public void issue(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        if (!StockIssue.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审批通过的领用单可发放过账，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getSubmittedBy(), operator.getOperatorId())
                || Objects.equals(current.getCreatedBy(), operator.getOperatorId())) {
            throw new ServiceException("库存确认人不能是提交人或制单人本人，请由其他库管员发放");
        }
        String fingerprint = fingerprint("ISSUE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        List<StockIssueLine> lines = listLines(companyId, id).stream()
                .filter(line -> StockIssueLine.LINE_PENDING.equals(line.getLineStatus()))
                .collect(Collectors.toList());
        if (lines.isEmpty()) {
            throw new ServiceException("没有待发放的领用明细");
        }
        txService.issuePosting(companyId, current, lines, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        if (!StockIssue.STATUS_DRAFT.equals(current.getStatus())
                && !StockIssue.STATUS_SUBMITTED.equals(current.getStatus())
                && !StockIssue.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("已发放的领用单不能取消（ISSUE-X07），请改用退库；当前状态："
                    + current.getStatus());
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockIssue patch = new StockIssue();
        patch.setStatus(StockIssue.STATUS_CANCELLED);
        patch.setIssueNo(current.getIssueNo());
        patch.setCancelledBy(operator.getOperatorId());
        patch.setCancelledAt(LocalDateTime.now());
        patch.setCancelReason(text);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, id, current.getStatus(), patch, SupplyActions.CANCEL,
                null, null, text, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockIssue current = require(companyId, id);
        if (!StockIssue.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿领用单可删除；已提交的请改用取消");
        }
        String fingerprint = fingerprint("REMOVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.remove(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void assertEditable(StockIssue current) {
        if (!StockIssue.STATUS_DRAFT.equals(current.getStatus())
                && !StockIssue.STATUS_REJECTED.equals(current.getStatus())) {
            throw new ServiceException("仅草稿领用单可提交，当前状态：" + current.getStatus());
        }
    }

    private void assertNotSelfReview(StockIssue current, OperatorContext operator, String action) {
        if (Objects.equals(current.getSubmittedBy(), operator.getOperatorId())
                || Objects.equals(current.getCreatedBy(), operator.getOperatorId())) {
            throw new ServiceException("不能由提交人/制单人本人" + action + "，请交由他人处理");
        }
    }

    private void applyHeader(StockIssue issue, StockIssueUpsertRequest request, Long companyId) {
        String type = StringUtils.hasText(request.getIssueType()) ? request.getIssueType().trim() : "ROUTINE";
        if (!ISSUE_TYPES.contains(type)) {
            throw new ServiceException("领用类型仅支持 ROUTINE/PROJECT/TEMP");
        }
        if (request.getIssueDate() == null) {
            issue.setIssueDate(LocalDateTime.now());
        } else {
            issue.setIssueDate(request.getIssueDate());
        }
        issue.setCompanyId(companyId);
        issue.setIssueType(type);
        issue.setApplicantId(request.getApplicantId());
        issue.setApplicantDeptId(request.getApplicantDeptId());
        issue.setRecipientId(request.getRecipientId() != null ? request.getRecipientId()
                : request.getApplicantId());
        issue.setRecipientDeptId(request.getRecipientDeptId() != null ? request.getRecipientDeptId()
                : request.getApplicantDeptId());
        issue.setTargetLocationId(request.getTargetLocationId());
        issue.setPurpose(requireText(request.getPurpose(), "领用事由", 500));
        issue.setRemark(trimToNull(request.getRemark(), 500));
    }

    private List<StockIssueLine> buildLines(Long companyId, List<StockIssueLineInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少填写一行领用明细");
        }
        if (inputs.size() > 100) {
            throw new ServiceException("领用明细最多 100 行");
        }
        List<StockIssueLine> lines = new ArrayList<>(inputs.size());
        int no = 1;
        for (StockIssueLineInput input : inputs) {
            if (input == null || input.getItemId() == null) {
                throw new ServiceException("第 " + no + " 行缺少物品");
            }
            if (input.getRequestedQty() == null || input.getRequestedQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + no + " 行请领数量必须大于 0");
            }
            Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                    .eq(Item::getId, input.getItemId())
                    .eq(Item::getCompanyId, companyId)
                    .last("LIMIT 1"));
            if (item == null) {
                throw new ServiceException("物品不存在或无权访问（行 " + no + "）");
            }
            if (!ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 非生效状态，不能领用");
            }
            if (!Integer.valueOf(1).equals(item.getInventoryControl())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 未纳入库存管理，不能领用出库");
            }
            StockIssueLine line = new StockIssueLine();
            line.setLineNo(no++);
            line.setItemId(item.getId());
            line.setItemCodeSnapshot(item.getItemCode());
            line.setItemNameSnapshot(item.getItemName());
            line.setLocationId(input.getLocationId());
            line.setLotNo(trimToNull(input.getLotNo(), 64));
            line.setUnitCode(item.getUnitCode());
            line.setRequestedQty(input.getRequestedQty());
            line.setReturnedQty(BigDecimal.ZERO);
            line.setLineStatus(StockIssueLine.LINE_PENDING);
            line.setRemark(trimToNull(input.getRemark(), 300));
            lines.add(line);
        }
        return lines;
    }

    private List<StockIssueLine> listLines(Long companyId, Long issueId) {
        return lineMapper.selectList(Wrappers.<StockIssueLine>lambdaQuery()
                .eq(StockIssueLine::getIssueId, issueId)
                .orderByAsc(StockIssueLine::getLineNo));
    }

    /** 动作可见性：服务端按状态 + 自审限制计算，前端只做展示。 */
    private List<String> actionsOf(StockIssue issue, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        boolean self = Objects.equals(issue.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(issue.getSubmittedBy(), operator.getOperatorId());
        String status = issue.getStatus();
        if (StockIssue.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT,
                    SupplyActions.CANCEL, SupplyActions.REMOVE));
        } else if (StockIssue.STATUS_SUBMITTED.equals(status)) {
            if (!self) {
                actions.addAll(Arrays.asList(SupplyActions.CONFIRM, SupplyActions.REJECT));
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockIssue.STATUS_APPROVED.equals(status)) {
            if (!self) {
                actions.add(StockIssueTxService.ACTION_ISSUE);
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockIssue.STATUS_REJECTED.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.CANCEL));
        } else if (StockIssue.STATUS_ISSUED.equals(status)) {
            // 已发放：退回走退库单，本单只读
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockIssueVO toVO(StockIssue issue, List<StockIssueLine> lines, OperatorContext operator) {
        StockIssueVO vo = new StockIssueVO();
        vo.setId(String.valueOf(issue.getId()));
        vo.setCompanyId(String.valueOf(issue.getCompanyId()));
        vo.setIssueNo(issue.getIssueNo());
        vo.setIssueDate(dateTime(issue.getIssueDate()));
        vo.setIssueType(issue.getIssueType());
        vo.setApplicantId(id(issue.getApplicantId()));
        vo.setApplicantDeptId(id(issue.getApplicantDeptId()));
        vo.setRecipientId(id(issue.getRecipientId()));
        vo.setRecipientDeptId(id(issue.getRecipientDeptId()));
        vo.setTargetLocationId(id(issue.getTargetLocationId()));
        vo.setPurpose(issue.getPurpose());
        vo.setStatus(issue.getStatus());
        vo.setReviewResult(issue.getReviewResult());
        vo.setReviewComment(issue.getReviewComment());
        vo.setReviewerId(id(issue.getReviewerId()));
        vo.setReviewedAt(dateTime(issue.getReviewedAt()));
        vo.setSubmittedBy(id(issue.getSubmittedBy()));
        vo.setSubmittedAt(dateTime(issue.getSubmittedAt()));
        vo.setIssuedBy(id(issue.getIssuedBy()));
        vo.setIssuedAt(dateTime(issue.getIssuedAt()));
        vo.setCancelledBy(id(issue.getCancelledBy()));
        vo.setCancelledAt(dateTime(issue.getCancelledAt()));
        vo.setCancelReason(issue.getCancelReason());
        vo.setRemark(issue.getRemark());
        vo.setCreatedBy(id(issue.getCreatedBy()));
        vo.setCreatedAt(dateTime(issue.getCreatedAt()));
        vo.setAvailableActions(actionsOf(issue, operator));
        if (lines != null) {
            vo.setLines(lines.stream().map(StockIssueServiceImpl::toLineVO).collect(Collectors.toList()));
        }
        return vo;
    }

    static StockIssueLineVO toLineVO(StockIssueLine line) {
        StockIssueLineVO vo = new StockIssueLineVO();
        vo.setId(String.valueOf(line.getId()));
        vo.setIssueId(id(line.getIssueId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemId(id(line.getItemId()));
        vo.setItemCode(line.getItemCodeSnapshot());
        vo.setItemName(line.getItemNameSnapshot());
        vo.setLocationId(id(line.getLocationId()));
        vo.setLotNo(line.getLotNo());
        vo.setUnitCode(line.getUnitCode());
        vo.setRequestedQty(decimal(line.getRequestedQty()));
        vo.setApprovedQty(decimal(line.getApprovedQty()));
        vo.setIssuedQty(decimal(line.getIssuedQty()));
        vo.setReturnedQty(decimal(line.getReturnedQty()));
        vo.setUnitCost(decimal(line.getUnitCost()));
        vo.setLineStatus(line.getLineStatus());
        vo.setRemark(line.getRemark());
        return vo;
    }

    private StockIssue require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少领用单ID");
        }
        StockIssue current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("领用单不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, StockIssueUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getIssueDate()), trim(request.getIssueType()),
                    str(request.getApplicantId()), str(request.getRecipientId()),
                    str(request.getTargetLocationId()), trim(request.getPurpose())));
            if (request.getLines() != null) {
                for (StockIssueLineInput line : request.getLines()) {
                    parts.addAll(Arrays.asList(str(line.getItemId()), str(line.getLocationId()),
                            trim(line.getLotNo()), String.valueOf(line.getRequestedQty())));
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
