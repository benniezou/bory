package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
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
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.domain.Acceptance;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.domain.BusinessExceptionOrder;
import com.bory.gad.purchase.domain.ExceptionAction;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.ReconciliationDiff;
import com.bory.gad.purchase.domain.Requisition;
import com.bory.gad.purchase.domain.StockInbound;
import com.bory.gad.purchase.dto.ExceptionActionRequest;
import com.bory.gad.purchase.dto.ExceptionQuery;
import com.bory.gad.purchase.dto.ExceptionUpsertRequest;
import com.bory.gad.purchase.mapper.AcceptanceMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import com.bory.gad.purchase.mapper.BusinessExceptionMapper;
import com.bory.gad.purchase.mapper.ExceptionActionMapper;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import com.bory.gad.purchase.mapper.ReconciliationDiffMapper;
import com.bory.gad.purchase.mapper.RequisitionMapper;
import com.bory.gad.purchase.mapper.StockInboundMapper;
import com.bory.gad.purchase.mapper.SupplyUserMapper;
import com.bory.gad.purchase.service.ExceptionService;
import com.bory.gad.purchase.support.LedgerRules;
import com.bory.gad.purchase.vo.ExceptionActionVO;
import com.bory.gad.purchase.vo.ExceptionVO;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 异常工单实现（GAD-02.1.10 冻结口径）。
 *
 * <p>状态机严格走 {@link LedgerRules#assertExceptionTransition}：
 * OPEN → ASSIGNED → PROCESSING → RESOLVED → PENDING_REVIEW → CLOSED，含 RETURNED 退回；
 * REOPENED 不是常驻状态——重开是动作 + reopen_count 累加，closed_at/closed_by 保留不清空。
 * 每个动作同事务落：主表 CAS → gad_exception_action 留痕 → 状态日志 → 审核留痕 → 幂等记录。
 * 自审禁止（§9 第 7 条）在服务端强制：复核人 ≠ 处理人且 ≠ 提交人。
 */
@Service
public class ExceptionServiceImpl implements ExceptionService {

    private static final Logger log = LoggerFactory.getLogger(ExceptionServiceImpl.class);

    private static final String BIZ = LedgerRules.BIZ_EXCEPTION;

    private static final String LABEL = "异常工单";

    /** 可双向校验的来源单据类型（§5 / §9 关闭检查第 1 项）。 */
    private static final Set<String> SOURCE_TYPES = Collections.unmodifiableSet(new LinkedHashSet<>(
            Arrays.asList("PURCHASE_REQUEST", "PURCHASE_TASK", "PURCHASE_EXECUTION", "ARRIVAL",
                    "ACCEPTANCE", "STOCK_INBOUND", LedgerRules.SOURCE_TYPE_DIFF)));

    private static final int PAGE_MAX_SIZE = 200;

    private final BusinessExceptionMapper exceptionMapper;

    private final ExceptionActionMapper actionMapper;

    private final SupplyUserMapper userMapper;

    private final RequisitionMapper requisitionMapper;

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseExecutionMapper executionMapper;

    private final ArrivalMapper arrivalMapper;

    private final AcceptanceMapper acceptanceMapper;

    private final StockInboundMapper inboundMapper;

    private final ReconciliationDiffMapper diffMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectMapper objectMapper;

    public ExceptionServiceImpl(BusinessExceptionMapper exceptionMapper, ExceptionActionMapper actionMapper,
                                SupplyUserMapper userMapper, RequisitionMapper requisitionMapper,
                                PurchaseTaskMapper taskMapper, PurchaseExecutionMapper executionMapper,
                                ArrivalMapper arrivalMapper, AcceptanceMapper acceptanceMapper,
                                StockInboundMapper inboundMapper, ReconciliationDiffMapper diffMapper,
                                AuditTrail auditTrail, IdempotencyGuard idempotencyGuard,
                                CompanyScopeResolver companyScopeResolver,
                                BusinessNumberGenerator numberGenerator, ObjectMapper objectMapper) {
        this.exceptionMapper = exceptionMapper;
        this.actionMapper = actionMapper;
        this.userMapper = userMapper;
        this.requisitionMapper = requisitionMapper;
        this.taskMapper = taskMapper;
        this.executionMapper = executionMapper;
        this.arrivalMapper = arrivalMapper;
        this.acceptanceMapper = acceptanceMapper;
        this.inboundMapper = inboundMapper;
        this.diffMapper = diffMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ExceptionVO> page(ExceptionQuery query) {
        if (query == null || query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        assertReadable(query.getCompanyId());
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        String keyword = trimToNull(query.getKeyword());
        IPage<BusinessExceptionOrder> source = exceptionMapper.selectPage(
                new Page<>(pageNum, pageSize), Wrappers.<BusinessExceptionOrder>lambdaQuery()
                        .eq(BusinessExceptionOrder::getCompanyId, query.getCompanyId())
                        .eq(StringUtils.hasText(query.getDomainCode()),
                                BusinessExceptionOrder::getDomainCode, trimToNull(query.getDomainCode()))
                        .eq(StringUtils.hasText(query.getExceptionType()),
                                BusinessExceptionOrder::getExceptionType, trimToNull(query.getExceptionType()))
                        .eq(StringUtils.hasText(query.getSeverity()),
                                BusinessExceptionOrder::getSeverity, trimToNull(query.getSeverity()))
                        .eq(StringUtils.hasText(query.getStatus()),
                                BusinessExceptionOrder::getStatus, trimToNull(query.getStatus()))
                        .eq(query.getAssignedTo() != null,
                                BusinessExceptionOrder::getAssignedTo, query.getAssignedTo())
                        .eq(StringUtils.hasText(query.getSourceType()),
                                BusinessExceptionOrder::getSourceType, trimToNull(query.getSourceType()))
                        .eq(query.getSourceId() != null,
                                BusinessExceptionOrder::getSourceId, query.getSourceId())
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(BusinessExceptionOrder::getExceptionNo, keyword)
                                .or().like(BusinessExceptionOrder::getExceptionTitle, keyword))
                        .apply(Integer.valueOf(1).equals(query.getOverdueOnly()),
                                "status NOT IN ('CLOSED','CANCELLED') AND due_date IS NOT NULL"
                                        + " AND due_date < CURDATE()")
                        .gt(Integer.valueOf(1).equals(query.getReopenedOnly()),
                                BusinessExceptionOrder::getReopenCount, 0)
                        .orderByDesc(BusinessExceptionOrder::getId));
        IPage<ExceptionVO> result = source.convert(this::toVO);
        fillNames(result.getRecords());
        for (ExceptionVO vo : result.getRecords()) {
            vo.setAvailableActions(adjudicate(vo, currentUserId()));
        }
        return result;
    }

    @Override
    public ExceptionVO detail(Long companyId, Long id) {
        BusinessExceptionOrder order = requireOrder(companyId, id);
        ExceptionVO vo = toVO(order);
        List<ExceptionActionVO> actions = new ArrayList<>();
        for (ExceptionAction action : actionMapper.selectByException(order.getCompanyId(), order.getId())) {
            actions.add(toActionVO(action));
        }
        vo.setActions(actions);
        vo.setSourceNo(resolveSourceNo(order));
        fillNames(Collections.singletonList(vo));
        vo.setAvailableActions(adjudicate(vo, currentUserId()));
        return vo;
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        BusinessExceptionOrder order = requireOrder(companyId, id);
        return adjudicate(toVO(order), currentUserId());
    }

    // ------------------------------------------------------------ 登记 / 更正

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(ExceptionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = ValueFormats.requireId(request.getCompanyId(), "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() != null) {
            throw new ServiceException("新建异常工单不允许携带ID");
        }
        String type = requireType(request.getExceptionType());
        String severity = requireSeverity(request.getSeverity());
        String title = ValueFormats.requireText(request.getExceptionTitle(), "异常标题", 200);
        if ("EX-08".equals(type) && isPermissionCase(request)) {
            // §5.3：越权类不进业务异常池，只走安全审计日志
            throw new ServiceException("越权 / 权限异常不登记业务工单，请提交安全审计通道");
        }
        String sourceType = requireSourceType(request.getSourceType());
        Long sourceId = ValueFormats.requireId(request.getSourceId(), "来源业务ID");
        assertSourceExists(companyId, sourceType, sourceId);
        BusinessExceptionOrder existing = exceptionMapper.selectOpenBySource(companyId, type, sourceType, sourceId);
        if (existing != null) {
            throw new ServiceException("同源未关闭异常已存在：" + existing.getExceptionNo()
                    + "，请在原工单上处理，勿重复开单");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CREATE", str(companyId), type,
                severity, sourceType, str(sourceId), title, str(request.getAssignedTo())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder order = new BusinessExceptionOrder();
        order.setCompanyId(companyId);
        order.setExceptionNo(numberGenerator.next(LedgerRules.NUMBER_EXCEPTION, null));
        order.setDomainCode(defaultTrim(request.getDomainCode(), "GAD-02", 32));
        order.setExceptionType(type);
        order.setSeverity(severity);
        order.setDueDate(request.getDueDate());
        order.setOverdueDays(0);
        order.setEscalationLevel(0);
        order.setSourceType(sourceType);
        order.setSourceId(sourceId);
        order.setSourceLineId(request.getSourceLineId());
        order.setExceptionTitle(title);
        order.setExceptionDetail(trimToNull(request.getExceptionDetail()));
        order.setEvidenceSnapshot(trimToNull(request.getEvidenceSnapshot()));
        order.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        order.setReopenCount(0);
        order.setOrgId(request.getOrgId());
        order.setDelFlag("0");
        order.setVersionNo(0);
        order.setCreatedBy(operator.getOperatorId());
        order.setCreatedAt(now);
        order.setUpdatedBy(operator.getOperatorId());
        order.setUpdatedAt(now);
        if (request.getAssignedTo() != null) {
            assertAssigneeActive(request.getAssignedTo());
            order.setStatus(LedgerRules.EX_ASSIGNED);
            order.setAssignedTo(request.getAssignedTo());
            order.setAssignedAt(now);
        } else {
            order.setStatus(LedgerRules.EX_OPEN);
        }
        exceptionMapper.insert(order);
        appendAction(order, LedgerRules.ACTION_CREATE, null, order.getStatus(),
                trimToNull(request.getRemark()), operator, now);
        auditTrail.logStatus(companyId, LedgerRules.LOG_EXCEPTION, order.getId(), StatusLog.DIM_BUSINESS,
                null, order.getStatus(), LedgerRules.ACTION_CREATE, operator,
                trimToNull(request.getRemark()));
        idempotencyGuard.record(BIZ, key, fingerprint, order.getId(), companyId, operator.getOperatorId());
        return String.valueOf(order.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ExceptionUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = ValueFormats.requireId(request.getCompanyId(), "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        BusinessExceptionOrder current = requireOrder(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        if (isTerminal(current.getStatus())) {
            throw new ServiceException("已关闭 / 已取消的工单不允许更正登记信息（G12：不改写既成事实）");
        }
        String title = ValueFormats.requireText(
                StringUtils.hasText(request.getExceptionTitle())
                        ? request.getExceptionTitle() : current.getExceptionTitle(), "异常标题", 200);
        String severity = StringUtils.hasText(request.getSeverity())
                ? requireSeverity(request.getSeverity()) : current.getSeverity();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "UPDATE", str(companyId),
                str(current.getId()), str(request.getVersion()), title, severity,
                String.valueOf(request.getDueDate())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(current, operator, now);
        patch.setExceptionTitle(title);
        patch.setSeverity(severity);
        if (StringUtils.hasText(request.getExceptionType())) {
            patch.setExceptionType(requireType(request.getExceptionType()));
        }
        if (StringUtils.hasText(request.getDomainCode())) {
            patch.setDomainCode(defaultTrim(request.getDomainCode(), current.getDomainCode(), 32));
        }
        if (request.getDueDate() != null) {
            patch.setDueDate(request.getDueDate());
        }
        if (request.getOrgId() != null) {
            patch.setOrgId(request.getOrgId());
        }
        patch.setExceptionDetail(trimToNull(request.getExceptionDetail()));
        if (request.getAttachmentRefs() != null && !request.getAttachmentRefs().isEmpty()) {
            patch.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        }
        exceptionMapper.updateById(patch);
        appendAction(current, LedgerRules.ACTION_UPDATE, current.getStatus(), current.getStatus(),
                "更正登记信息", operator, now);
        logBusiness(current, current.getStatus(), current.getStatus(),
                LedgerRules.ACTION_UPDATE, operator, "更正登记信息");
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    // ------------------------------------------------------------ 状态动作（每个端点独立，禁止通用 updateStatus）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String assign(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "ASSIGN");
        if (!LedgerRules.EX_OPEN.equals(ctx.current.getStatus())
                && !LedgerRules.EX_ASSIGNED.equals(ctx.current.getStatus())
                && !LedgerRules.EX_CLOSED.equals(ctx.current.getStatus())) {
            throw new ServiceException("当前状态 " + ctx.current.getStatus() + " 不支持指派责任人");
        }
        Long target = ValueFormats.requireId(request.getAssignedTo(), "目标处理人");
        assertAssigneeActive(target);
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_ASSIGNED);
        patch.setAssignedTo(target);
        patch.setAssignedAt(now);
        if (request.getOrgId() != null) {
            patch.setOrgId(request.getOrgId());
        }
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_ASSIGNED);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_ASSIGN, ctx.current.getStatus(),
                LedgerRules.EX_ASSIGNED, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_ASSIGNED,
                LedgerRules.ACTION_ASSIGN, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String process(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "PROCESS");
        assertHandler(ctx.current, ctx.operator, "接手处理");
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_PROCESSING);
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_PROCESSING);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_PROCESS, ctx.current.getStatus(),
                LedgerRules.EX_PROCESSING, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_PROCESSING,
                LedgerRules.ACTION_PROCESS, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resolve(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "RESOLVE");
        assertHandler(ctx.current, ctx.operator, "提交处理结论");
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_RESOLVED);
        String resolution = ValueFormats.requireText(request.getResolution(), "处理结论", 2000);
        String resolutionType = requireResolutionType(request.getResolutionType());
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_RESOLVED);
        patch.setResolution(resolution);
        patch.setResolutionType(resolutionType);
        patch.setResolvedBy(ctx.operator.getOperatorId());
        patch.setResolvedAt(now);
        if (request.getDueDate() != null) {
            patch.setDueDate(request.getDueDate());
        }
        if (request.getAttachmentRefs() != null && !request.getAttachmentRefs().isEmpty()) {
            patch.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        }
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_RESOLVE, ctx.current.getStatus(),
                LedgerRules.EX_RESOLVED, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_RESOLVED,
                LedgerRules.ACTION_RESOLVE, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitReview(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "SUBMIT_REVIEW");
        assertHandler(ctx.current, ctx.operator, "提交复核");
        if (ctx.current.getResolvedBy() == null && LedgerRules.EX_PROCESSING.equals(ctx.current.getStatus())) {
            throw new ServiceException("尚未提交处理结论，不能直接送复核（§9 第 6 项：责任人须先提交）");
        }
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_PENDING_REVIEW);
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_PENDING_REVIEW);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_SUBMIT_REVIEW, ctx.current.getStatus(),
                LedgerRules.EX_PENDING_REVIEW, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_PENDING_REVIEW,
                LedgerRules.ACTION_SUBMIT_REVIEW, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String review(ExceptionActionRequest request, String rawKey) {
        return closeThroughReview(request, rawKey, LedgerRules.ACTION_REVIEW_APPROVE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String rejectReview(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "REVIEW_REJECT");
        if (!LedgerRules.EX_PENDING_REVIEW.equals(ctx.current.getStatus())) {
            throw new ServiceException("仅待复核工单可驳回，当前状态：" + ctx.current.getStatus());
        }
        assertNotSelfReview(ctx.current, ctx.operator, "复核驳回");
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_RETURNED);
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_RETURNED);
        patch.setVerifiedBy(ctx.operator.getOperatorId());
        patch.setVerifiedAt(now);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_REVIEW_REJECT, ctx.current.getStatus(),
                LedgerRules.EX_RETURNED, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_RETURNED,
                LedgerRules.ACTION_REVIEW_REJECT, ctx.operator, ctx.note);
        logReviewTrail(ctx.current, LedgerRules.ACTION_REVIEW_REJECT, LedgerRules.EX_PENDING_REVIEW,
                LedgerRules.EX_RETURNED, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String close(ExceptionActionRequest request, String rawKey) {
        return closeThroughReview(request, rawKey, LedgerRules.ACTION_CLOSE);
    }

    /** 复核通过与人工直接关闭同走 PENDING_REVIEW → CLOSED，检查清单一致（§9 八项）。 */
    private String closeThroughReview(ExceptionActionRequest request, String rawKey, String actionCode) {
        ActionCtx ctx = prepare(request, rawKey, actionCode);
        if (!LedgerRules.EX_PENDING_REVIEW.equals(ctx.current.getStatus())) {
            throw new ServiceException(actionCode + " 仅允许从 PENDING_REVIEW 进入 CLOSED，当前状态："
                    + ctx.current.getStatus() + "（状态矩阵 X1：禁止跨越）");
        }
        assertNotSelfReview(ctx.current, ctx.operator, actionCode);
        assertClosable(ctx.current, ctx.note);
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_CLOSED);
        patch.setVerifiedBy(ctx.operator.getOperatorId());
        patch.setVerifiedAt(now);
        // G9：关闭印记保留，重开不清空
        patch.setClosedBy(ctx.operator.getOperatorId());
        patch.setClosedAt(now);
        if (request.getAttachmentRefs() != null && !request.getAttachmentRefs().isEmpty()) {
            patch.setAttachmentRefs(writeJson(request.getAttachmentRefs()));
        }
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, actionCode, ctx.current.getStatus(), LedgerRules.EX_CLOSED,
                ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_CLOSED,
                actionCode, ctx.operator, ctx.note);
        logReviewTrail(ctx.current, actionCode, LedgerRules.EX_PENDING_REVIEW,
                LedgerRules.EX_CLOSED, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reopen(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "REOPEN");
        if (!LedgerRules.EX_CLOSED.equals(ctx.current.getStatus())) {
            throw new ServiceException("仅已关闭工单可重开，当前状态：" + ctx.current.getStatus());
        }
        // 裁决 4：重开回到 PROCESSING，不设 REOPENED 常驻状态；closed_at/closed_by 保留
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_PROCESSING);
        if (ctx.current.getAssignedTo() == null) {
            throw new ServiceException("重开前请先指派责任人");
        }
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_PROCESSING);
        patch.setReopenCount(nvl(ctx.current.getReopenCount()) + 1);
        // G9：此前处理 / 审核 / 关闭历史全部保留（updateById 忽略 null，天然不清空）
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_REOPEN, ctx.current.getStatus(),
                LedgerRules.EX_PROCESSING, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_PROCESSING,
                LedgerRules.ACTION_REOPEN, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancel(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "CANCEL");
        transitionToClosedGuard(ctx.current.getStatus(), LedgerRules.EX_CANCELLED);
        if (!StringUtils.hasText(ctx.note)) {
            throw new ServiceException("取消原因必填（误报说明）");
        }
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(LedgerRules.EX_CANCELLED);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_CANCEL, ctx.current.getStatus(),
                LedgerRules.EX_CANCELLED, ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), LedgerRules.EX_CANCELLED,
                LedgerRules.ACTION_CANCEL, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String escalate(ExceptionActionRequest request, String rawKey) {
        ActionCtx ctx = prepare(request, rawKey, "ESCALATE");
        if (isTerminal(ctx.current.getStatus())) {
            throw new ServiceException("已关闭 / 已取消的工单不再升级");
        }
        // 升级只改标记与层级，不动业务状态（02.1.10 §8 / 状态总表 ST-09）
        LocalDateTime now = LocalDateTime.now();
        BusinessExceptionOrder patch = actionPatch(ctx.current, ctx.operator, now);
        patch.setStatus(ctx.current.getStatus());
        patch.setEscalationLevel(nvl(ctx.current.getEscalationLevel()) + 1);
        patch.setEscalatedAt(now);
        exceptionMapper.updateById(patch);
        appendAction(ctx.current, LedgerRules.ACTION_ESCALATE, ctx.current.getStatus(),
                ctx.current.getStatus(), ctx.note, ctx.operator, now);
        logBusiness(ctx.current, ctx.current.getStatus(), ctx.current.getStatus(),
                LedgerRules.ACTION_ESCALATE, ctx.operator, ctx.note);
        return finish(ctx, LedgerRules.BIZ_EXCEPTION);
    }

    // ------------------------------------------------------------ 内部：动作前置与守卫

    /** 动作编排上下文：登录人 / 幂等键 / 当前单 / 指纹（重放则短路）。 */
    private static final class ActionCtx {
        OperatorContext operator;
        String key;
        BusinessExceptionOrder current;
        String note;
        String fingerprint;
        Long replayed;
    }

    private ActionCtx prepare(ExceptionActionRequest request, String rawKey, String tag) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = ValueFormats.requireId(request.getCompanyId(), "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        BusinessExceptionOrder current = requireOrder(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), LABEL);
        assertVersion(current, request.getVersion());
        String note = trimToNull(request.getNote());
        if (note != null && note.length() > 1000) {
            throw new ServiceException("动作说明超长，最多 1000 字符");
        }
        ActionCtx ctx = new ActionCtx();
        ctx.operator = operator;
        ctx.key = key;
        ctx.current = current;
        ctx.note = note;
        ctx.fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, tag, str(companyId), str(current.getId()),
                str(request.getVersion()), note, str(request.getAssignedTo()),
                trim(request.getResolution()), trim(request.getResolutionType()),
                String.valueOf(request.getDueDate()), String.valueOf(request.getOrgId())));
        ctx.replayed = idempotencyGuard.findReplayResult(BIZ, key, ctx.fingerprint);
        if (ctx.replayed != null) {
            return ctx;
        }
        return ctx;
    }

    private String finish(ActionCtx ctx, String biz) {
        if (ctx.replayed != null) {
            return String.valueOf(ctx.replayed);
        }
        idempotencyGuard.record(biz, ctx.key, ctx.fingerprint, ctx.current.getId(),
                ctx.current.getCompanyId(), ctx.operator.getOperatorId());
        return String.valueOf(ctx.current.getId());
    }

    private void transitionToClosedGuard(String from, String to) {
        LedgerRules.assertExceptionTransition(from, to);
    }

    private void assertHandler(BusinessExceptionOrder current, OperatorContext operator, String action) {
        if (current.getAssignedTo() == null) {
            throw new ServiceException("工单尚未指派责任人，不能「" + action + "」");
        }
        if (!Objects.equals(current.getAssignedTo(), operator.getOperatorId())) {
            throw new ServiceException("仅责任人本人可「" + action + "」（§11）");
        }
    }

    /** §9 第 7 条：复核人 ≠ 处理人且 ≠ 提交人，后端强制，前端隐藏按钮不算。 */
    private void assertNotSelfReview(BusinessExceptionOrder current, OperatorContext operator, String action) {
        Long uid = operator.getOperatorId();
        if (uid == null || uid.equals(current.getResolvedBy())) {
            throw new ServiceException("禁止自审：" + action + " 人不得是处理结论提交人（PR-EX-024）");
        }
        if (uid.equals(current.getCreatedBy())) {
            throw new ServiceException("登记人不得复核自己登记的工单结论");
        }
    }

    /** §9 关闭检查清单，落成代码；来源未达终态 / 无附件时允许以「关闭理由」显式豁免。 */
    private void assertClosable(BusinessExceptionOrder current, String note) {
        if (!StringUtils.hasText(note)) {
            throw new ServiceException("关闭必须写明关闭理由 / 处置结论说明");
        }
        // 2 原因已查明：resolution_type 非空（resolve 动作已保证，这里兜底）
        if (!StringUtils.hasText(current.getResolutionType())) {
            throw new ServiceException("处理方案未确定（resolution_type 为空），不能关闭");
        }
        // 3 处理措施已执行：存在 RESOLVE 动作记录
        boolean acted = false;
        for (ExceptionAction action : actionMapper.selectByException(current.getCompanyId(), current.getId())) {
            if (LedgerRules.ACTION_RESOLVE.equals(action.getActionCode())) {
                acted = true;
                break;
            }
        }
        if (!acted) {
            throw new ServiceException("无处理执行留痕，不能关闭（§9 第 3 项）");
        }
        // 1+4 来源单据存在且已处置；未处置须以关闭理由说明（G11：异常关闭 ≠ 来源单据关闭，不自动联动）
        if (!isSourceSettled(current)) {
            // note 必填已在入口校验，视为显式写明理由放行，留痕进动作记录
            logBusiness(current, current.getStatus(), current.getStatus(), "CLOSE_WITH_UNSETTLED_NOTE",
                    OperatorContext.current(), "来源单据未达终态，依据关闭理由放行：" + note);
        }
        // 5 附件完整：EX-07 / EX-08 属高危，须有证据引用
        boolean evidenceRequired = "EX-07".equals(current.getExceptionType())
                || "EX-08".equals(current.getExceptionType());
        if (evidenceRequired && !StringUtils.hasText(current.getAttachmentRefs())
                && !StringUtils.hasText(current.getEvidenceSnapshot())) {
            throw new ServiceException("该异常等级要求证据 / 附件完整，不能关闭（§9 第 5 项）");
        }
    }

    // ------------------------------------------------------------ 内部：来源单据双向引用校验

    private void assertSourceExists(Long companyId, String sourceType, Long sourceId) {
        if (!SOURCE_TYPES.contains(sourceType)) {
            return;
        }
        if (sourceNo(companyId, sourceType, sourceId) == null) {
            throw new ServiceException("来源单据不存在或无权访问：" + sourceType + "/" + sourceId);
        }
    }

    /** 来源单据是否已处置（终态）；未知来源类型视为已处置（由关闭理由兜底）。 */
    private boolean isSourceSettled(BusinessExceptionOrder current) {
        String type = current.getSourceType();
        Long id = current.getSourceId();
        Long companyId = current.getCompanyId();
        if (type == null || id == null) {
            return false;
        }
        switch (type) {
            case "PURCHASE_REQUEST": {
                Requisition row = requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                        .eq(Requisition::getId, id).eq(Requisition::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row != null && Arrays.asList("COMPLETED", "CLOSED", "CANCELLED")
                        .contains(row.getStatus());
            }
            case "PURCHASE_TASK": {
                PurchaseTask row = taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                        .eq(PurchaseTask::getId, id).eq(PurchaseTask::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row != null && Arrays.asList(PurchaseTask.STATUS_COMPLETED,
                        PurchaseTask.STATUS_CLOSED, PurchaseTask.STATUS_CANCELLED).contains(row.getStatus());
            }
            case "PURCHASE_EXECUTION": {
                PurchaseExecution row = executionMapper.selectOne(Wrappers.<PurchaseExecution>lambdaQuery()
                        .eq(PurchaseExecution::getId, id).eq(PurchaseExecution::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row != null && Arrays.asList(PurchaseExecution.STATUS_CONFIRMED,
                        PurchaseExecution.STATUS_REVERSED, PurchaseExecution.STATUS_CANCELLED)
                        .contains(row.getStatus());
            }
            case "ARRIVAL": {
                Arrival row = arrivalMapper.selectOne(Wrappers.<Arrival>lambdaQuery()
                        .eq(Arrival::getId, id).eq(Arrival::getCompanyId, companyId).last("LIMIT 1"));
                return row != null && Arrays.asList(Arrival.STATUS_ACCEPTED, Arrival.STATUS_REJECTED,
                        Arrival.STATUS_CANCELLED).contains(row.getStatus());
            }
            case "ACCEPTANCE": {
                Acceptance row = acceptanceMapper.selectOne(Wrappers.<Acceptance>lambdaQuery()
                        .eq(Acceptance::getId, id).eq(Acceptance::getCompanyId, companyId).last("LIMIT 1"));
                return row != null && Arrays.asList(Acceptance.STATUS_ACCEPTED, Acceptance.STATUS_REJECTED,
                        Acceptance.STATUS_CANCELLED).contains(row.getStatus());
            }
            case "STOCK_INBOUND": {
                StockInbound row = inboundMapper.selectOne(Wrappers.<StockInbound>lambdaQuery()
                        .eq(StockInbound::getId, id).eq(StockInbound::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row != null && Arrays.asList(StockInbound.STATUS_CONFIRMED,
                        StockInbound.STATUS_REVERSED, StockInbound.STATUS_CANCELLED).contains(row.getStatus());
            }
            case LedgerRules.SOURCE_TYPE_DIFF: {
                ReconciliationDiff row = diffMapper.selectOne(Wrappers.<ReconciliationDiff>lambdaQuery()
                        .eq(ReconciliationDiff::getId, id).eq(ReconciliationDiff::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row != null && LedgerRules.DIFF_STATUS_CLOSED.equals(row.getStatus());
            }
            default:
                return true;
        }
    }

    private String resolveSourceNo(BusinessExceptionOrder order) {
        return sourceNo(order.getCompanyId(), order.getSourceType(), order.getSourceId());
    }

    /** 按来源类型取单号快照（跨切片读一律带 company_id 谓词）。 */
    private String sourceNo(Long companyId, String sourceType, Long sourceId) {
        if (companyId == null || sourceType == null || sourceId == null) {
            return null;
        }
        switch (sourceType) {
            case "PURCHASE_REQUEST": {
                Requisition row = requisitionMapper.selectOne(Wrappers.<Requisition>lambdaQuery()
                        .eq(Requisition::getId, sourceId).eq(Requisition::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getRequestNo();
            }
            case "PURCHASE_TASK": {
                PurchaseTask row = taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                        .eq(PurchaseTask::getId, sourceId).eq(PurchaseTask::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getTaskNo();
            }
            case "PURCHASE_EXECUTION": {
                PurchaseExecution row = executionMapper.selectOne(Wrappers.<PurchaseExecution>lambdaQuery()
                        .eq(PurchaseExecution::getId, sourceId).eq(PurchaseExecution::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getExecutionNo();
            }
            case "ARRIVAL": {
                Arrival row = arrivalMapper.selectOne(Wrappers.<Arrival>lambdaQuery()
                        .eq(Arrival::getId, sourceId).eq(Arrival::getCompanyId, companyId).last("LIMIT 1"));
                return row == null ? null : row.getArrivalNo();
            }
            case "ACCEPTANCE": {
                Acceptance row = acceptanceMapper.selectOne(Wrappers.<Acceptance>lambdaQuery()
                        .eq(Acceptance::getId, sourceId).eq(Acceptance::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getReceiptNo();
            }
            case "STOCK_INBOUND": {
                StockInbound row = inboundMapper.selectOne(Wrappers.<StockInbound>lambdaQuery()
                        .eq(StockInbound::getId, sourceId).eq(StockInbound::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getInboundNo();
            }
            case LedgerRules.SOURCE_TYPE_DIFF: {
                ReconciliationDiff row = diffMapper.selectOne(Wrappers.<ReconciliationDiff>lambdaQuery()
                        .eq(ReconciliationDiff::getId, sourceId).eq(ReconciliationDiff::getCompanyId, companyId)
                        .last("LIMIT 1"));
                return row == null ? null : row.getDiffNo();
            }
            default:
                return null;
        }
    }

    /** 分派目标必须存在于 sys_user 且未删除（del_flag='0'，brief 口径）。 */
    private void assertAssigneeActive(Long userId) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(userId);
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object candidate = row.get("userId");
            if (candidate != null && Long.valueOf(candidate.toString()).equals(userId)) {
                return;
            }
        }
        throw new ServiceException("目标处理人不存在或已删除：" + userId);
    }

    // ------------------------------------------------------------ 内部：服务端权限裁决

    /** availableActions = 当前状态 × 权限码 × 是否本人（自审禁止），前端只认这里的结果。 */
    private List<String> adjudicate(ExceptionVO vo, Long uid) {
        List<String> actions = new ArrayList<>();
        String status = vo.getStatus();
        boolean handler = uid != null && String.valueOf(uid).equals(vo.getAssignedTo());
        boolean terminal = LedgerRules.EX_CLOSED.equals(status) || LedgerRules.EX_CANCELLED.equals(status);
        if (terminal) {
            if (LedgerRules.EX_CLOSED.equals(status) && can(SupplyPermissions.EXCEPTION_REOPEN)) {
                actions.add(LedgerRules.ACTION_REOPEN);
            }
            return actions;
        }
        if (can(SupplyPermissions.EXCEPTION_ADD) && (LedgerRules.EX_OPEN.equals(status)
                || LedgerRules.EX_ASSIGNED.equals(status) || LedgerRules.EX_PROCESSING.equals(status))) {
            actions.add(LedgerRules.ACTION_UPDATE);
        }
        if (can(SupplyPermissions.EXCEPTION_ASSIGN) && (LedgerRules.EX_OPEN.equals(status)
                || LedgerRules.EX_ASSIGNED.equals(status))) {
            actions.add(LedgerRules.ACTION_ASSIGN);
        }
        if (can(SupplyPermissions.EXCEPTION_ASSIGN)) {
            actions.add(LedgerRules.ACTION_ESCALATE);
        }
        if (can(SupplyPermissions.EXCEPTION_CLOSE)) {
            actions.add(LedgerRules.ACTION_CANCEL);
        }
        if (can(SupplyPermissions.EXCEPTION_RESOLVE) && handler) {
            if (LedgerRules.EX_ASSIGNED.equals(status) || LedgerRules.EX_RETURNED.equals(status)) {
                actions.add(LedgerRules.ACTION_PROCESS);
            }
            if (LedgerRules.EX_PROCESSING.equals(status)) {
                actions.add(LedgerRules.ACTION_RESOLVE);
                actions.add(LedgerRules.ACTION_SUBMIT_REVIEW);
            }
            if (LedgerRules.EX_RESOLVED.equals(status) || LedgerRules.EX_RETURNED.equals(status)) {
                actions.add(LedgerRules.ACTION_SUBMIT_REVIEW);
            }
        }
        if (LedgerRules.EX_PENDING_REVIEW.equals(status) && !String.valueOf(uid).equals(vo.getResolvedBy())
                && !String.valueOf(uid).equals(vo.getCreatedBy())) {
            if (can(SupplyPermissions.EXCEPTION_REVIEW)) {
                actions.add(LedgerRules.ACTION_REVIEW_APPROVE);
                actions.add(LedgerRules.ACTION_REVIEW_REJECT);
            }
            if (can(SupplyPermissions.EXCEPTION_CLOSE)) {
                actions.add(LedgerRules.ACTION_CLOSE);
            }
        }
        return actions;
    }

    // ------------------------------------------------------------ 内部：装载与留痕

    private BusinessExceptionOrder requireOrder(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或工单ID");
        }
        assertReadable(companyId);
        BusinessExceptionOrder current = exceptionMapper.selectOne(
                Wrappers.<BusinessExceptionOrder>lambdaQuery()
                        .eq(BusinessExceptionOrder::getId, id)
                        .eq(BusinessExceptionOrder::getCompanyId, companyId)
                        .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("异常工单不存在或无权访问");
        }
        return current;
    }

    /** 服务端收窄：请求公司不在数据权限内就拒，绝不用前端值放大范围。 */
    private void assertReadable(Long companyId) {
        OperatorContext operator = OperatorContext.current();
        if (!companyScopeResolver.readScope(operator.getOperatorId()).contains(companyId)) {
            throw new ServiceException("无权访问该公司的异常工单");
        }
    }

    private void assertVersion(BusinessExceptionOrder current, Integer version) {
        if (!Objects.equals(current.getVersionNo(), version)) {
            throw new ServiceException("工单已被他人修改（当前版本 " + current.getVersionNo()
                    + "），请刷新后重试");
        }
    }

    private BusinessExceptionOrder actionPatch(BusinessExceptionOrder current, OperatorContext operator,
                                               LocalDateTime now) {
        BusinessExceptionOrder patch = new BusinessExceptionOrder();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(current.getVersionNo());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        return patch;
    }

    private void appendAction(BusinessExceptionOrder order, String actionCode, String from, String to,
                              String note, OperatorContext operator, LocalDateTime now) {
        ExceptionAction action = new ExceptionAction();
        action.setCompanyId(order.getCompanyId());
        action.setExceptionId(order.getId());
        action.setActionCode(actionCode);
        action.setFromStatus(from);
        action.setToStatus(to);
        action.setActionNote(note);
        action.setOperatorId(operator.getOperatorId());
        action.setOperatorName(operator.getOperatorName());
        action.setCreatedAt(now);
        actionMapper.insert(action);
    }

    private void logBusiness(BusinessExceptionOrder order, String from, String to, String actionCode,
                             OperatorContext operator, String reason) {
        auditTrail.logStatus(order.getCompanyId(), LedgerRules.LOG_EXCEPTION, order.getId(),
                StatusLog.DIM_BUSINESS, from, to, actionCode, operator, reason);
    }

    /** 关闭审核登记进 gad_review_record（§5.2：不新建审核表）。 */
    private void logReviewTrail(BusinessExceptionOrder order, String action, String from, String to,
                                OperatorContext operator, String opinion) {
        auditTrail.logReview(order.getCompanyId(), LedgerRules.LOG_EXCEPTION, order.getId(),
                order.getExceptionNo(), action, from, to, operator, opinion, null);
    }

    // ------------------------------------------------------------ 内部：出参与小件

    private ExceptionVO toVO(BusinessExceptionOrder order) {
        ExceptionVO vo = new ExceptionVO();
        vo.setId(ValueFormats.id(order.getId()));
        vo.setCompanyId(ValueFormats.id(order.getCompanyId()));
        vo.setExceptionNo(order.getExceptionNo());
        vo.setDomainCode(order.getDomainCode());
        vo.setExceptionType(order.getExceptionType());
        vo.setSeverity(order.getSeverity());
        vo.setStatus(order.getStatus());
        vo.setDueDate(order.getDueDate() == null ? null : order.getDueDate().toString());
        vo.setOverdueDays(overdueDays(order));
        vo.setEscalationLevel(nvl(order.getEscalationLevel()));
        vo.setEscalatedAt(ValueFormats.dateTime(order.getEscalatedAt()));
        vo.setSourceType(order.getSourceType());
        vo.setSourceId(ValueFormats.id(order.getSourceId()));
        vo.setSourceLineId(ValueFormats.id(order.getSourceLineId()));
        vo.setExceptionTitle(order.getExceptionTitle());
        vo.setExceptionDetail(order.getExceptionDetail());
        vo.setEvidenceSnapshot(order.getEvidenceSnapshot());
        vo.setAssignedTo(ValueFormats.id(order.getAssignedTo()));
        vo.setOrgId(ValueFormats.id(order.getOrgId()));
        vo.setAssignedAt(ValueFormats.dateTime(order.getAssignedAt()));
        vo.setResolution(order.getResolution());
        vo.setResolutionType(order.getResolutionType());
        vo.setAttachmentRefs(parseRefs(order.getAttachmentRefs()));
        vo.setReopenCount(nvl(order.getReopenCount()));
        vo.setResolvedBy(ValueFormats.id(order.getResolvedBy()));
        vo.setResolvedAt(ValueFormats.dateTime(order.getResolvedAt()));
        vo.setVerifiedBy(ValueFormats.id(order.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(order.getVerifiedAt()));
        vo.setClosedBy(ValueFormats.id(order.getClosedBy()));
        vo.setClosedAt(ValueFormats.dateTime(order.getClosedAt()));
        vo.setCreatedBy(ValueFormats.id(order.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(order.getCreatedAt()));
        vo.setVersion(order.getVersionNo());
        return vo;
    }

    private ExceptionActionVO toActionVO(ExceptionAction action) {
        ExceptionActionVO vo = new ExceptionActionVO();
        vo.setId(ValueFormats.id(action.getId()));
        vo.setExceptionId(ValueFormats.id(action.getExceptionId()));
        vo.setActionCode(action.getActionCode());
        vo.setFromStatus(action.getFromStatus());
        vo.setToStatus(action.getToStatus());
        vo.setActionNote(action.getActionNote());
        vo.setAttachmentRefs(parseRefs(action.getAttachmentRefs()));
        vo.setOperatorId(ValueFormats.id(action.getOperatorId()));
        vo.setOperatorName(action.getOperatorName());
        vo.setCreatedAt(ValueFormats.dateTime(action.getCreatedAt()));
        return vo;
    }

    /** 逾期天数按查询时点自然日算（无定时任务翻转，§8 / 裁决 11）。 */
    private static Integer overdueDays(BusinessExceptionOrder order) {
        boolean terminal = LedgerRules.EX_CLOSED.equals(order.getStatus())
                || LedgerRules.EX_CANCELLED.equals(order.getStatus());
        if (terminal || order.getDueDate() == null) {
            return nvl(order.getOverdueDays());
        }
        long days = ChronoUnit.DAYS.between(order.getDueDate(), LocalDate.now());
        return (int) Math.max(days, 0L);
    }

    private void fillNames(List<ExceptionVO> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (ExceptionVO vo : rows) {
            addId(ids, vo.getAssignedTo());
            addId(ids, vo.getResolvedBy());
            addId(ids, vo.getVerifiedBy());
            addId(ids, vo.getClosedBy());
            addId(ids, vo.getCreatedBy());
        }
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> names = new HashMap<>();
        for (Map<String, Object> row : userMapper.selectDisplayNames(ids)) {
            Object userId = row.get("userId");
            if (userId == null) {
                continue;
            }
            Object nick = row.get("nickName");
            Object login = row.get("userName");
            names.put(Long.valueOf(userId.toString()),
                    nick == null ? (login == null ? null : login.toString()) : nick.toString());
        }
        for (ExceptionVO vo : rows) {
            vo.setAssignedToName(names.get(parseLong(vo.getAssignedTo())));
            vo.setResolvedByName(names.get(parseLong(vo.getResolvedBy())));
            vo.setVerifiedByName(names.get(parseLong(vo.getVerifiedBy())));
            vo.setClosedByName(names.get(parseLong(vo.getClosedBy())));
            vo.setCreatedByName(names.get(parseLong(vo.getCreatedBy())));
        }
    }

    // ------------------------------------------------------------ 内部：校验与序列化小件

    private String requireType(String value) {
        String type = ValueFormats.requireText(value, "异常类型", 16);
        if (!LedgerRules.EX_TYPES.contains(type)) {
            throw new ServiceException("异常类型仅支持 EX-01~EX-08");
        }
        return type;
    }

    private String requireSeverity(String value) {
        String severity = ValueFormats.requireText(value, "严重等级", 16);
        if (!LedgerRules.EX_SEVERITIES.contains(severity)) {
            throw new ServiceException("严重等级仅支持 LOW/MEDIUM/HIGH/CRITICAL");
        }
        return severity;
    }

    private String requireSourceType(String value) {
        String type = ValueFormats.requireText(value, "来源业务类型", 48);
        if (!SOURCE_TYPES.contains(type)) {
            throw new ServiceException("来源业务类型仅支持："
                    + StringUtils.collectionToCommaDelimitedString(SOURCE_TYPES));
        }
        return type;
    }

    private String requireResolutionType(String value) {
        String type = ValueFormats.requireText(value, "解决方式", 32);
        if (!LedgerRules.EX_RESOLUTION_TYPES.contains(type)) {
            throw new ServiceException("解决方式仅支持 CORRECTED/REVERSED/WAIVED/CLOSED_WITH_NOTE/OTHER");
        }
        return type;
    }

    /** §5.3：EX-08 中的越权 / 权限异常子类不进业务池，只走安全审计。 */
    private static boolean isPermissionCase(ExceptionUpsertRequest request) {
        String source = request.getSourceType();
        return "SECURITY_AUDIT".equals(source) || "PERMISSION".equals(source);
    }

    private static boolean isTerminal(String status) {
        return LedgerRules.EX_CLOSED.equals(status) || LedgerRules.EX_CANCELLED.equals(status);
    }

    private static Long currentUserId() {
        try {
            return OperatorContext.current().getOperatorId();
        } catch (Exception ex) {
            log.warn("ExceptionServiceImpl 获取当前登录用户ID失败，按未登录处理", ex);
            return null;
        }
    }

    private static boolean can(String permission) {
        try {
            return com.bory.common.utils.SecurityUtils.hasPermi(permission);
        } catch (Exception ex) {
            log.warn("权限校验异常，按无权限处理: permission={}", permission, ex);
            return false;
        }
    }

    private String writeJson(List<String> refs) {
        if (refs == null || refs.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(refs);
        } catch (tools.jackson.core.JacksonException ex) {
            throw new ServiceException("附件引用格式无效");
        }
    }

    private List<String> parseRefs(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            throw new ServiceException("附件引用格式异常，请联系管理员核对工单数据");
        }
    }

    private static String defaultTrim(String value, String fallback, int maxLength) {
        String trimmed = trimToNull(value);
        String result = trimmed == null ? fallback : trimmed;
        if (result != null && result.length() > maxLength) {
            throw new ServiceException("字段超长（最多 " + maxLength + " 字符）");
        }
        return result;
    }

    private static void addId(Set<Long> ids, String value) {
        Long parsed = parseLong(value);
        if (parsed != null) {
            ids.add(parsed);
        }
    }

    private static Long parseLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
