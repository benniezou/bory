package com.bory.gad.affair.service.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.domain.ServiceItemRequirement;
import com.bory.gad.affair.catalog.mapper.ServiceItemMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemRequirementMapper;
import com.bory.gad.affair.service.constants.ServiceRequestConstants;
import com.bory.gad.affair.service.domain.ServiceEvaluation;
import com.bory.gad.affair.service.domain.ServiceHandlingRecord;
import com.bory.gad.affair.service.domain.ServiceRequest;
import com.bory.gad.affair.service.domain.ServiceRequestLine;
import com.bory.gad.affair.service.dto.ServiceEvaluationRequest;
import com.bory.gad.affair.service.dto.ServiceRequestLineInput;
import com.bory.gad.affair.service.dto.ServiceRequestQuery;
import com.bory.gad.affair.service.dto.ServiceRequestUpsertRequest;
import com.bory.gad.affair.service.mapper.ServiceRequestMapper;
import com.bory.gad.affair.service.service.IServiceRequestService;
import com.bory.gad.affair.service.vo.ServiceEvaluationVO;
import com.bory.gad.affair.service.vo.ServiceHandlingRecordVO;
import com.bory.gad.affair.service.vo.ServiceRequestDetailVO;
import com.bory.gad.affair.service.vo.ServiceRequestLineVO;
import com.bory.gad.affair.service.vo.ServiceRequestVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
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
 * 行政服务申请编排（GAD-09.3 / 09.4 / 09.5）。
 *
 * <p>状态机：DRAFT(草稿) → SUBMITTED(已提交) → ACCEPTED(已受理) / REJECTED(已驳回)；
 * ACCEPTED → PROCESSING(处理中)；PROCESSING → WAITING_CONFIRM(待确认) / COMPLETED(已完成)；
 * WAITING_CONFIRM → COMPLETED（申请人确认）/ PROCESSING（退回重开）；
 * SUBMITTED → WITHDRAWN（申请人撤回）；DRAFT/SUBMITTED/ACCEPTED/PROCESSING → CANCELLED（取消）；
 * COMPLETED → 评价（每单一条，仅申请人本人）。
 *
 * <p>角色分离：审核/驳回不得由申请人或制单人本人执行；仅申请人本人可撤回、确认完成、评价；
 * 审核字段直接落在申请单上，不走工作流引擎；同公司内数据隔离。
 *
 * <p>已知缺口（待主会话登记）：评价后不可修改/追加评价。
 */
@Service
public class ServiceRequestServiceImpl implements IServiceRequestService {

    private static final String BIZ = ServiceRequestTxService.BIZ;

    private final ServiceRequestTxService txService;

    private final ServiceRequestMapper requestMapper;

    private final ServiceItemMapper serviceItemMapper;

    private final ServiceItemRequirementMapper requirementMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public ServiceRequestServiceImpl(ServiceRequestTxService txService, ServiceRequestMapper requestMapper,
                                     ServiceItemMapper serviceItemMapper,
                                     ServiceItemRequirementMapper requirementMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver,
                                     BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.requestMapper = requestMapper;
        this.serviceItemMapper = serviceItemMapper;
        this.requirementMapper = requirementMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ServiceRequestVO> page(ServiceRequestQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ServiceRequest> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ServiceRequest>lambdaQuery()
                .eq(ServiceRequest::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getRequestStatus()), ServiceRequest::getRequestStatus,
                        trim(query.getRequestStatus()))
                .eq(query.getServiceItemId() != null, ServiceRequest::getServiceItemId, query.getServiceItemId())
                .eq(query.getApplicantId() != null, ServiceRequest::getApplicantId, query.getApplicantId())
                .eq(StringUtils.hasText(query.getPriority()), ServiceRequest::getPriority, trim(query.getPriority()))
                .ge(query.getRequestedFrom() != null, ServiceRequest::getRequestedAt, query.getRequestedFrom())
                .le(query.getRequestedTo() != null, ServiceRequest::getRequestedAt, query.getRequestedTo())
                .orderByDesc(ServiceRequest::getCreatedAt)
                .orderByDesc(ServiceRequest::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ServiceRequest::getRequestNo, kw).or()
                    .like(ServiceRequest::getRequestTitle, kw));
        }
        IPage<ServiceRequest> source = requestMapper.selectPage(page, wrapper);
        Page<ServiceRequestVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(request -> toVO(request, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ServiceRequestDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        ServiceRequest request = require(company, id);
        ServiceRequestDetailVO vo = new ServiceRequestDetailVO();
        fillVO(vo, request, OperatorContext.current());
        List<ServiceRequestLine> lines = txService.listLines(request.getId());
        vo.setLines(lines == null ? new ArrayList<>()
                : lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        List<ServiceHandlingRecord> records = txService.listHandlingRecords(request.getId());
        vo.setHandlingRecords(records == null ? new ArrayList<>()
                : records.stream().map(this::toHandlingVO).collect(Collectors.toList()));
        vo.setEvaluation(toEvaluationVO(txService.findEvaluation(request.getId())));
        return vo;
    }

    @Override
    public List<ServiceHandlingRecordVO> handlingRecords(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        ServiceRequest request = require(company, id);
        List<ServiceHandlingRecord> records = txService.listHandlingRecords(request.getId());
        if (records == null) {
            return new ArrayList<>();
        }
        return records.stream().map(this::toHandlingVO).collect(Collectors.toList());
    }

    @Override
    public ServiceEvaluationVO evaluation(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        ServiceRequest request = require(company, id);
        return toEvaluationVO(txService.findEvaluation(request.getId()));
    }

    // ------------------------------------------------------------ 申请单维护

    @Override
    public String create(ServiceRequestUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ServiceRequestConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ServiceItem item = requireActiveItem(companyId, request.getServiceItemId());
        LocalDateTime requestedAt = request.getRequestedAt() == null ? LocalDateTime.now() : request.getRequestedAt();
        LocalDateTime expected = request.getExpectedCompleteAt();
        assertExpectedTime(requestedAt, expected);
        List<ServiceRequestLine> lines = buildLines(item.getId(), request.getLines());
        ServiceRequest entity = new ServiceRequest();
        entity.setCompanyId(companyId);
        entity.setApplicantId(operator.getOperatorId());
        entity.setApplicantName(operator.getOperatorName());
        entity.setRequestStatus(ServiceRequestConstants.STATUS_DRAFT);
        fillHeader(entity, request, item, requestedAt, expected);
        entity.setRequestNo(numberGenerator.next(ServiceRequestConstants.NUMBER_REQUEST, companyId));
        return String.valueOf(txService.create(entity, lines, operator, key, fingerprint));
    }

    @Override
    public void update(ServiceRequestUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少申请单ID");
        }
        String fingerprint = fingerprint(ServiceRequestConstants.ACTION_EDIT, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, request.getId());
        if (!ServiceRequestConstants.STATUS_DRAFT.equals(current.getRequestStatus())) {
            throw new ServiceException("仅草稿申请可修改，当前状态：" + current.getRequestStatus());
        }
        ServiceItem item = requireActiveItem(companyId, request.getServiceItemId());
        LocalDateTime requestedAt = request.getRequestedAt() == null ? current.getRequestedAt() : request.getRequestedAt();
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
        LocalDateTime expected = request.getExpectedCompleteAt();
        assertExpectedTime(requestedAt, expected);
        List<ServiceRequestLine> lines = buildLines(item.getId(), request.getLines());
        ServiceRequest patch = new ServiceRequest();
        patch.setId(current.getId());
        fillHeader(patch, request, item, requestedAt, expected);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateDraft(companyId, current, patch, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 申请单状态动作

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_SUBMIT,
                str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_DRAFT.equals(current.getRequestStatus())) {
            throw new ServiceException("仅草稿申请可提交，当前状态：" + current.getRequestStatus());
        }
        List<ServiceRequestLine> lines = txService.listLines(current.getId());
        if (lines == null || lines.isEmpty()) {
            throw new ServiceException("请至少填写一条申请明细");
        }
        requireActiveItem(companyId, current.getServiceItemId());
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_SUBMITTED);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, current.getId(), ServiceRequestConstants.STATUS_DRAFT, patch,
                ServiceRequestConstants.ACTION_SUBMIT, null, operator, key, fingerprint);
    }

    @Override
    public void accept(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(comment, 1000, "审核意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_ACCEPT,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_SUBMITTED.equals(current.getRequestStatus())) {
            throw new ServiceException("仅已提交申请可审核，当前状态：" + current.getRequestStatus());
        }
        assertNotApplicantOrCreator(current, operator, "审核");
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_ACCEPTED);
        patch.setReviewResult(ServiceRequestConstants.REVIEW_APPROVED);
        patch.setReviewComment(text);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_ACCEPT,
                operator, null, null, null, null, now);
        txService.review(companyId, current.getId(), current.getRequestNo(),
                ServiceRequestConstants.STATUS_SUBMITTED, patch,
                ServiceRequestConstants.LINE_STATUS_PENDING, ServiceRequestConstants.LINE_STATUS_ACCEPTED,
                record, ServiceRequestConstants.ACTION_ACCEPT, current.getReviewResult(),
                ServiceRequestConstants.REVIEW_APPROVED, text, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.requireText(reason, "驳回原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_REJECT,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_SUBMITTED.equals(current.getRequestStatus())) {
            throw new ServiceException("仅已提交申请可审核，当前状态：" + current.getRequestStatus());
        }
        assertNotApplicantOrCreator(current, operator, "审核");
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_REJECTED);
        patch.setReviewResult(ServiceRequestConstants.REVIEW_REJECTED);
        patch.setReviewComment(text);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_PROCESS,
                operator, null, null, "驳回：" + text, null, now);
        txService.review(companyId, current.getId(), current.getRequestNo(),
                ServiceRequestConstants.STATUS_SUBMITTED, patch,
                ServiceRequestConstants.LINE_STATUS_PENDING, ServiceRequestConstants.LINE_STATUS_REJECTED,
                record, ServiceRequestConstants.ACTION_REJECT, current.getReviewResult(),
                ServiceRequestConstants.REVIEW_REJECTED, text, operator, key, fingerprint);
    }

    @Override
    public void assign(Long companyIdRaw, Long id, Long nextHandlerId, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long next = ValueFormats.requireId(nextHandlerId, "新处理人");
        String remarkText = ValueFormats.trimToNull(remark, 1000, "处理说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_ASSIGN,
                str(companyId), str(id), str(next), trim(remarkText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_ACCEPTED.equals(current.getRequestStatus())) {
            throw new ServiceException("仅已受理的申请可指派处理人，当前状态：" + current.getRequestStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_PROCESSING);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_ASSIGN,
                operator, previous, next, null, remarkText, now);
        txService.handle(companyId, current.getId(), ServiceRequestConstants.STATUS_ACCEPTED, patch, record,
                false, null, ServiceRequestConstants.ACTION_ASSIGN, remarkText, operator, key, fingerprint);
    }

    @Override
    public void transfer(Long companyIdRaw, Long id, Long nextHandlerId, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        Long next = ValueFormats.requireId(nextHandlerId, "新处理人");
        if (Objects.equals(next, operator.getOperatorId())) {
            throw new ServiceException("不能将申请转交给自己");
        }
        String remarkText = ValueFormats.trimToNull(remark, 1000, "转交说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_TRANSFER,
                str(companyId), str(id), str(next), trim(remarkText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        String status = current.getRequestStatus();
        if (!ServiceRequestConstants.STATUS_ACCEPTED.equals(status)
                && !ServiceRequestConstants.STATUS_PROCESSING.equals(status)) {
            throw new ServiceException("仅已受理或处理中的申请可转交，当前状态：" + status);
        }
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        if (previous != null && previous.equals(next)) {
            throw new ServiceException("新处理人与当前处理人相同");
        }
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(status);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_TRANSFER,
                operator, previous, next, null, remarkText, now);
        txService.handle(companyId, current.getId(), status, patch, record, false, null,
                ServiceRequestConstants.ACTION_TRANSFER, remarkText, operator, key, fingerprint);
    }

    @Override
    public void process(Long companyIdRaw, Long id, String handlingResult, String handlingRemark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String resultText = ValueFormats.trimToNull(handlingResult, 2000, "处理结果");
        String remarkText = ValueFormats.trimToNull(handlingRemark, 1000, "处理说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_PROCESS,
                str(companyId), str(id), trim(resultText), trim(remarkText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        String status = current.getRequestStatus();
        if (!ServiceRequestConstants.STATUS_ACCEPTED.equals(status)
                && !ServiceRequestConstants.STATUS_PROCESSING.equals(status)) {
            throw new ServiceException("仅已受理或处理中的申请可记录处理，当前状态：" + status);
        }
        LocalDateTime now = LocalDateTime.now();
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_PROCESSING);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_PROCESS,
                operator, previous, operator.getOperatorId(), resultText, remarkText, now);
        txService.handle(companyId, current.getId(), status, patch, record, false, null,
                ServiceRequestConstants.ACTION_PROCESS, remarkText, operator, key, fingerprint);
    }

    @Override
    public void waitAction(Long companyIdRaw, Long id, String handlingRemark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String remarkText = ValueFormats.requireText(handlingRemark, "等待说明", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_WAIT,
                str(companyId), str(id), trim(remarkText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_PROCESSING.equals(current.getRequestStatus())) {
            throw new ServiceException("仅处理中的申请可标记等待，当前状态：" + current.getRequestStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_PROCESSING);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_WAIT,
                operator, previous, operator.getOperatorId(), null, remarkText, now);
        txService.handle(companyId, current.getId(), ServiceRequestConstants.STATUS_PROCESSING, patch, record,
                false, null, ServiceRequestConstants.ACTION_WAIT, remarkText, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, String handlingResult, String handlingRemark,
                         String resultDescription, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String resultText = ValueFormats.requireText(handlingResult, "处理结果", 2000);
        String remarkText = ValueFormats.trimToNull(handlingRemark, 1000, "处理说明");
        String lineResult = ValueFormats.trimToNull(resultDescription, 1000, "明细处理结果");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_COMPLETE,
                str(companyId), str(id), trim(resultText), trim(remarkText), trim(lineResult)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_PROCESSING.equals(current.getRequestStatus())) {
            throw new ServiceException("仅处理中的申请可完成，当前状态：" + current.getRequestStatus());
        }
        ServiceItem item = findServiceItem(companyId, current.getServiceItemId());
        boolean requireConfirmation = item == null || item.getRequireConfirmation() == null
                || item.getRequireConfirmation() != 0;
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(requireConfirmation ? ServiceRequestConstants.STATUS_WAITING_CONFIRM
                : ServiceRequestConstants.STATUS_COMPLETED);
        if (!requireConfirmation) {
            patch.setCompletedAt(now);
        }
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_COMPLETE,
                operator, previous, operator.getOperatorId(), resultText, remarkText, now);
        txService.handle(companyId, current.getId(), ServiceRequestConstants.STATUS_PROCESSING, patch, record,
                true, lineResult, ServiceRequestConstants.ACTION_COMPLETE, resultText, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(comment, 1000, "确认意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_CONFIRM,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_WAITING_CONFIRM.equals(current.getRequestStatus())) {
            throw new ServiceException("仅待确认的申请可确认完成，当前状态：" + current.getRequestStatus());
        }
        if (!Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("仅申请人本人可确认完成");
        }
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_COMPLETED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(now);
        patch.setCompletedAt(now);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        txService.transition(companyId, current.getId(), ServiceRequestConstants.STATUS_WAITING_CONFIRM,
                patch, ServiceRequestConstants.ACTION_CONFIRM, text, operator, key, fingerprint);
    }

    @Override
    public void reopen(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.requireText(reason, "重开原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_REOPEN,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_WAITING_CONFIRM.equals(current.getRequestStatus())) {
            throw new ServiceException("仅待确认的申请可退回重开，当前状态：" + current.getRequestStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_PROCESSING);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        Long previous = currentHandlerId(txService.latestHandling(current.getId()));
        ServiceHandlingRecord record = buildHandling(companyId, ServiceRequestConstants.HANDLING_REOPEN,
                operator, previous, operator.getOperatorId(), null, text, now);
        txService.reopen(companyId, current.getId(), patch, record, text, operator, key, fingerprint);
    }

    @Override
    public void withdraw(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(reason, 1000, "撤回原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_WITHDRAW,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_SUBMITTED.equals(current.getRequestStatus())) {
            throw new ServiceException("仅已提交申请可撤回，当前状态：" + current.getRequestStatus());
        }
        if (!Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("仅申请人本人可撤回申请");
        }
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_WITHDRAWN);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, current.getId(), ServiceRequestConstants.STATUS_SUBMITTED, patch,
                ServiceRequestConstants.ACTION_WITHDRAW, text, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.requireText(reason, "取消原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_CANCEL,
                str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceRequest current = require(companyId, id);
        String status = current.getRequestStatus();
        if (!ServiceRequestConstants.CANCELLABLE_STATUSES.contains(status)) {
            throw new ServiceException("当前状态不可取消：" + status);
        }
        ServiceRequest patch = new ServiceRequest();
        patch.setRequestStatus(ServiceRequestConstants.STATUS_CANCELLED);
        patch.setVersion(ValueFormats.nextVersion(current.getVersion()));
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, current.getId(), status, patch,
                ServiceRequestConstants.ACTION_CANCEL, text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 评价

    @Override
    public String evaluate(Long companyIdRaw, Long id, ServiceEvaluationRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ServiceRequestConstants.ACTION_EVALUATE,
                str(companyId), str(id), str(request.getServiceScore()), str(request.getResponseScore()),
                str(request.getQualityScore()), trim(request.getEvaluationContent())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ServiceRequest current = require(companyId, id);
        if (!ServiceRequestConstants.STATUS_COMPLETED.equals(current.getRequestStatus())) {
            throw new ServiceException("仅已完成的服务申请可评价，当前状态：" + current.getRequestStatus());
        }
        if (!Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("仅申请人本人可评价");
        }
        if (txService.findEvaluation(current.getId()) != null) {
            throw new ServiceException("该申请单已评价");
        }
        validateScore(request.getServiceScore(), true, "服务评分");
        validateScore(request.getResponseScore(), false, "响应评分");
        validateScore(request.getQualityScore(), false, "质量评分");
        ServiceEvaluation evaluation = new ServiceEvaluation();
        evaluation.setCompanyId(companyId);
        evaluation.setRequestId(current.getId());
        evaluation.setEvaluatorId(operator.getOperatorId());
        evaluation.setEvaluatorName(operator.getOperatorName());
        evaluation.setServiceScore(request.getServiceScore());
        evaluation.setResponseScore(request.getResponseScore());
        evaluation.setQualityScore(request.getQualityScore());
        evaluation.setEvaluationContent(ValueFormats.trimToNull(request.getEvaluationContent(), 2000, "评价内容"));
        return String.valueOf(txService.createEvaluation(companyId, evaluation, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 私有辅助

    private void fillHeader(ServiceRequest target, ServiceRequestUpsertRequest request, ServiceItem item,
                            LocalDateTime requestedAt, LocalDateTime expected) {
        target.setSiteId(request.getSiteId());
        target.setServiceItemId(item.getId());
        target.setServiceCodeSnapshot(item.getServiceCode());
        target.setServiceNameSnapshot(item.getServiceName());
        target.setDepartmentId(request.getDepartmentId());
        target.setDepartmentName(ValueFormats.trimToNull(request.getDepartmentName(), 128, "部门名称"));
        target.setContactMobile(ValueFormats.trimToNull(request.getContactMobile(), 64, "联系电话"));
        target.setRequestTitle(ValueFormats.requireText(request.getRequestTitle(), "申请标题", 255));
        target.setRequestDescription(ValueFormats.trimToNull(request.getRequestDescription(), 3000, "申请说明"));
        target.setPriority(normalizePriority(request.getPriority()));
        target.setRequestedAt(requestedAt);
        target.setExpectedCompleteAt(expected);
        target.setLocationId(request.getLocationId());
        target.setLocationSnapshot(ValueFormats.trimToNull(request.getLocationSnapshot(), 500, "地点快照"));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private ServiceItem requireActiveItem(Long companyId, Long serviceItemId) {
        Long itemId = ValueFormats.requireId(serviceItemId, "服务项目");
        ServiceItem item = findServiceItem(companyId, itemId);
        if (item == null) {
            throw new ServiceException("服务项目不存在或无权访问");
        }
        if (!ServiceCatalogConstants.STATUS_ACTIVE.equals(item.getStatus())) {
            throw new ServiceException("服务项目已停用，不能发起申请");
        }
        return item;
    }

    private ServiceItem findServiceItem(Long companyId, Long serviceItemId) {
        if (serviceItemId == null) {
            return null;
        }
        return serviceItemMapper.selectOne(Wrappers.<ServiceItem>lambdaQuery()
                .eq(ServiceItem::getCompanyId, companyId)
                .eq(ServiceItem::getId, serviceItemId)
                .last("LIMIT 1"));
    }

    private List<ServiceRequestLine> buildLines(Long serviceItemId, List<ServiceRequestLineInput> inputs) {
        List<ServiceRequestLine> lines = new ArrayList<>();
        if (inputs == null) {
            return lines;
        }
        int index = 0;
        for (ServiceRequestLineInput input : inputs) {
            if (input == null) {
                throw new ServiceException("申请明细不能为空");
            }
            index++;
            ServiceRequestLine line = new ServiceRequestLine();
            line.setLineNo(index);
            line.setLineName(ValueFormats.requireText(input.getLineName(), "明细名称", 128));
            if (input.getRequirementId() != null) {
                ServiceItemRequirement requirement = requirementMapper.selectOne(
                        Wrappers.<ServiceItemRequirement>lambdaQuery()
                                .eq(ServiceItemRequirement::getId, input.getRequirementId())
                                .eq(ServiceItemRequirement::getServiceItemId, serviceItemId)
                                .last("LIMIT 1"));
                if (requirement == null) {
                    throw new ServiceException("办理要求不存在或不属于所选服务项目");
                }
                line.setRequirementId(requirement.getId());
            }
            if (input.getRequestedQuantity() != null
                    && input.getRequestedQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("申请数量必须大于 0");
            }
            line.setRequestedQuantity(input.getRequestedQuantity());
            line.setUnitCode(ValueFormats.trimToNull(input.getUnitCode(), 32, "计量单位"));
            line.setLineDescription(ValueFormats.trimToNull(input.getLineDescription(), 1000, "明细说明"));
            line.setLineStatus(ServiceRequestConstants.LINE_STATUS_PENDING);
            lines.add(line);
        }
        return lines;
    }

    private ServiceHandlingRecord buildHandling(Long companyId, String handlingType, OperatorContext operator,
                                                Long previousHandlerId, Long nextHandlerId,
                                                String handlingResult, String handlingRemark,
                                                LocalDateTime handledAt) {
        ServiceHandlingRecord record = new ServiceHandlingRecord();
        record.setCompanyId(companyId);
        record.setHandlingNo(numberGenerator.next(ServiceRequestConstants.NUMBER_HANDLING, companyId));
        record.setHandlingType(handlingType);
        record.setHandlerId(operator.getOperatorId());
        record.setHandlerName(operator.getOperatorName());
        record.setPreviousHandlerId(previousHandlerId);
        record.setNextHandlerId(nextHandlerId);
        record.setHandlingResult(handlingResult);
        record.setHandlingRemark(handlingRemark);
        record.setHandledAt(handledAt);
        return record;
    }

    private void assertNotApplicantOrCreator(ServiceRequest current, OperatorContext operator, String action) {
        Long operatorId = operator.getOperatorId();
        if (Objects.equals(current.getApplicantId(), operatorId)
                || Objects.equals(current.getCreatedBy(), operatorId)) {
            throw new ServiceException("不能由申请人/制单人本人" + action + "，请交由他人处理");
        }
    }

    private void assertExpectedTime(LocalDateTime requestedAt, LocalDateTime expected) {
        if (expected != null && expected.isBefore(requestedAt)) {
            throw new ServiceException("期望完成时间不能早于申请时间");
        }
    }

    private static Long currentHandlerId(ServiceHandlingRecord latest) {
        if (latest == null) {
            return null;
        }
        return latest.getNextHandlerId() != null ? latest.getNextHandlerId() : latest.getHandlerId();
    }

    private ServiceRequest require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少申请单ID");
        }
        ServiceRequest current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("服务申请不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, ServiceRequestUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getSiteId()), str(request.getServiceItemId()),
                    str(request.getDepartmentId()), trim(request.getDepartmentName()),
                    trim(request.getContactMobile()), trim(request.getRequestTitle()),
                    trim(request.getRequestDescription()), trim(request.getPriority()),
                    str(request.getRequestedAt()), str(request.getExpectedCompleteAt()),
                    str(request.getLocationId()), trim(request.getLocationSnapshot()),
                    trim(request.getRemark())));
            List<ServiceRequestLineInput> lines = request.getLines();
            if (lines != null) {
                for (ServiceRequestLineInput line : lines) {
                    if (line == null) {
                        parts.add("null");
                        continue;
                    }
                    parts.addAll(Arrays.asList(str(line.getRequirementId()), trim(line.getLineName()),
                            trim(line.getLineDescription()), str(line.getRequestedQuantity()),
                            trim(line.getUnitCode())));
                }
            }
        }
        return RequestFingerprint.of(parts);
    }

    private static String normalizePriority(String raw) {
        if (!StringUtils.hasText(raw)) {
            return ServiceRequestConstants.PRIORITY_NORMAL;
        }
        String priority = raw.trim().toUpperCase();
        if (!ServiceRequestConstants.ALL_PRIORITIES.contains(priority)) {
            throw new ServiceException("优先级不正确，仅支持 LOW/NORMAL/HIGH/URGENT");
        }
        return priority;
    }

    private static void validateScore(Integer score, boolean required, String fieldName) {
        if (score == null) {
            if (required) {
                throw new ServiceException(fieldName + "不能为空");
            }
            return;
        }
        if (score < 1 || score > 5) {
            throw new ServiceException(fieldName + "必须在 1-5 之间");
        }
    }

    private ServiceRequestVO toVO(ServiceRequest request, OperatorContext operator) {
        ServiceRequestVO vo = new ServiceRequestVO();
        fillVO(vo, request, operator);
        return vo;
    }

    private void fillVO(ServiceRequestVO vo, ServiceRequest request, OperatorContext operator) {
        vo.setId(ValueFormats.id(request.getId()));
        vo.setCompanyId(ValueFormats.id(request.getCompanyId()));
        vo.setSiteId(ValueFormats.id(request.getSiteId()));
        vo.setRequestNo(request.getRequestNo());
        vo.setServiceItemId(ValueFormats.id(request.getServiceItemId()));
        vo.setServiceCodeSnapshot(request.getServiceCodeSnapshot());
        vo.setServiceNameSnapshot(request.getServiceNameSnapshot());
        vo.setApplicantId(ValueFormats.id(request.getApplicantId()));
        vo.setApplicantName(request.getApplicantName());
        vo.setDepartmentId(ValueFormats.id(request.getDepartmentId()));
        vo.setDepartmentName(request.getDepartmentName());
        vo.setContactMobile(request.getContactMobile());
        vo.setRequestTitle(request.getRequestTitle());
        vo.setRequestDescription(request.getRequestDescription());
        vo.setPriority(request.getPriority());
        vo.setRequestedAt(ValueFormats.dateTime(request.getRequestedAt()));
        vo.setExpectedCompleteAt(ValueFormats.dateTime(request.getExpectedCompleteAt()));
        vo.setLocationId(ValueFormats.id(request.getLocationId()));
        vo.setLocationSnapshot(request.getLocationSnapshot());
        vo.setRequestStatus(request.getRequestStatus());
        vo.setReviewResult(request.getReviewResult());
        vo.setReviewComment(request.getReviewComment());
        vo.setReviewedBy(ValueFormats.id(request.getReviewedBy()));
        vo.setReviewedAt(ValueFormats.dateTime(request.getReviewedAt()));
        vo.setConfirmedBy(ValueFormats.id(request.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(request.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(request.getCompletedAt()));
        vo.setRemark(request.getRemark());
        vo.setVersion(request.getVersion());
        vo.setCreatedBy(ValueFormats.id(request.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(request.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(request.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(request.getUpdatedAt()));
        vo.setAvailableActions(actionsOf(request, operator));
    }

    private List<String> actionsOf(ServiceRequest request, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        String status = request.getRequestStatus();
        Long operatorId = operator.getOperatorId();
        boolean applicant = Objects.equals(request.getApplicantId(), operatorId);
        boolean creator = Objects.equals(request.getCreatedBy(), operatorId);
        if (ServiceRequestConstants.STATUS_DRAFT.equals(status)) {
            actions.add(ServiceRequestConstants.ACTION_EDIT);
            actions.add(ServiceRequestConstants.ACTION_SUBMIT);
            actions.add(ServiceRequestConstants.ACTION_CANCEL);
        } else if (ServiceRequestConstants.STATUS_SUBMITTED.equals(status)) {
            if (!applicant && !creator) {
                actions.add(ServiceRequestConstants.ACTION_ACCEPT);
                actions.add(ServiceRequestConstants.ACTION_REJECT);
            }
            if (applicant) {
                actions.add(ServiceRequestConstants.ACTION_WITHDRAW);
            }
            actions.add(ServiceRequestConstants.ACTION_CANCEL);
        } else if (ServiceRequestConstants.STATUS_ACCEPTED.equals(status)) {
            actions.add(ServiceRequestConstants.ACTION_ASSIGN);
            actions.add(ServiceRequestConstants.ACTION_TRANSFER);
            actions.add(ServiceRequestConstants.ACTION_PROCESS);
            actions.add(ServiceRequestConstants.ACTION_CANCEL);
        } else if (ServiceRequestConstants.STATUS_PROCESSING.equals(status)) {
            actions.add(ServiceRequestConstants.ACTION_TRANSFER);
            actions.add(ServiceRequestConstants.ACTION_PROCESS);
            actions.add(ServiceRequestConstants.ACTION_WAIT);
            actions.add(ServiceRequestConstants.ACTION_COMPLETE);
            actions.add(ServiceRequestConstants.ACTION_CANCEL);
        } else if (ServiceRequestConstants.STATUS_WAITING_CONFIRM.equals(status)) {
            if (applicant) {
                actions.add(ServiceRequestConstants.ACTION_CONFIRM);
            }
            actions.add(ServiceRequestConstants.ACTION_REOPEN);
        } else if (ServiceRequestConstants.STATUS_COMPLETED.equals(status)) {
            if (applicant) {
                actions.add(ServiceRequestConstants.ACTION_EVALUATE);
            }
            actions.add(ServiceRequestConstants.ACTION_VIEW);
        } else {
            actions.add(ServiceRequestConstants.ACTION_VIEW);
        }
        return actions;
    }

    private ServiceRequestLineVO toLineVO(ServiceRequestLine line) {
        ServiceRequestLineVO vo = new ServiceRequestLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setRequestId(ValueFormats.id(line.getRequestId()));
        vo.setLineNo(line.getLineNo());
        vo.setRequirementId(ValueFormats.id(line.getRequirementId()));
        vo.setLineName(line.getLineName());
        vo.setLineDescription(line.getLineDescription());
        vo.setRequestedQuantity(ValueFormats.decimal(line.getRequestedQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setLineStatus(line.getLineStatus());
        vo.setResultDescription(line.getResultDescription());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(line.getUpdatedAt()));
        return vo;
    }

    private ServiceHandlingRecordVO toHandlingVO(ServiceHandlingRecord record) {
        ServiceHandlingRecordVO vo = new ServiceHandlingRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setRequestId(ValueFormats.id(record.getRequestId()));
        vo.setHandlingNo(record.getHandlingNo());
        vo.setHandlingType(record.getHandlingType());
        vo.setHandlerId(ValueFormats.id(record.getHandlerId()));
        vo.setHandlerName(record.getHandlerName());
        vo.setHandlingDepartmentId(ValueFormats.id(record.getHandlingDepartmentId()));
        vo.setPreviousHandlerId(ValueFormats.id(record.getPreviousHandlerId()));
        vo.setNextHandlerId(ValueFormats.id(record.getNextHandlerId()));
        vo.setHandlingResult(record.getHandlingResult());
        vo.setHandlingRemark(record.getHandlingRemark());
        vo.setHandledAt(ValueFormats.dateTime(record.getHandledAt()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        return vo;
    }

    private ServiceEvaluationVO toEvaluationVO(ServiceEvaluation evaluation) {
        if (evaluation == null) {
            return null;
        }
        ServiceEvaluationVO vo = new ServiceEvaluationVO();
        vo.setId(ValueFormats.id(evaluation.getId()));
        vo.setCompanyId(ValueFormats.id(evaluation.getCompanyId()));
        vo.setRequestId(ValueFormats.id(evaluation.getRequestId()));
        vo.setEvaluatorId(ValueFormats.id(evaluation.getEvaluatorId()));
        vo.setEvaluatorName(evaluation.getEvaluatorName());
        vo.setServiceScore(evaluation.getServiceScore());
        vo.setResponseScore(evaluation.getResponseScore());
        vo.setQualityScore(evaluation.getQualityScore());
        vo.setEvaluationContent(evaluation.getEvaluationContent());
        vo.setEvaluatedAt(ValueFormats.dateTime(evaluation.getEvaluatedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(evaluation.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
