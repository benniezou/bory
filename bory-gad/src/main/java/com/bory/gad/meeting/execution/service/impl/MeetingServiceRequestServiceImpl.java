package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestLineRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestQuery;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestUpsertRequest;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.IMeetingServiceRequestService;
import com.bory.gad.meeting.execution.vo.MeetingServiceRequestLineVO;
import com.bory.gad.meeting.execution.vo.MeetingServiceRequestVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * GAD-04 批次5D 会议服务申请编排（gad_meeting_service_request + gad_meeting_service_request_line）。
 *
 * <p>服务申请单号由 {@code BusinessNumberGenerator.next("GAD_MEETING_SERVICE", null)} 自动发放，
 * 手工传入 serviceNo 直接拒绝；明细随主档提交整单替换，仅 DRAFT 状态可编辑/替换。
 *
 * <p>状态机：DRAFT →(submit) SUBMITTED；SUBMITTED →(confirm) CONFIRMED / →(reject，必填原因) REJECTED；
 * CONFIRMED/REJECTED →(assign/process) PROCESSING；PROCESSING →(assign，改派) PROCESSING；
 * PROCESSING →(complete，必填执行结果) COMPLETED；DRAFT/SUBMITTED/CONFIRMED/PROCESSING →(cancel，必填原因) CANCELLED。
 * 确认人不得为申请人（职责分离）。
 */
@Service
public class MeetingServiceRequestServiceImpl implements IMeetingServiceRequestService {

    private static final String BIZ = MeetingExecutionConstants.BIZ_SERVICE_REQUEST;

    private final MeetingServiceRequestTxService txService;

    private final MeetingServiceRequestMapper requestMapper;

    private final MeetingServiceRequestLineMapper lineMapper;

    private final MeetingInfoMapper meetingInfoMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingServiceRequestServiceImpl(MeetingServiceRequestTxService txService,
                                           MeetingServiceRequestMapper requestMapper,
                                           MeetingServiceRequestLineMapper lineMapper,
                                           MeetingInfoMapper meetingInfoMapper,
                                           BusinessNumberGenerator numberGenerator,
                                           IdempotencyGuard idempotencyGuard,
                                           CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.requestMapper = requestMapper;
        this.lineMapper = lineMapper;
        this.meetingInfoMapper = meetingInfoMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<MeetingServiceRequestVO> page(MeetingServiceRequestQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingExecutionSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingServiceRequest> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingServiceRequest>lambdaQuery()
                .eq(MeetingServiceRequest::getCompanyId, companyId)
                .eq(query.getMeetingId() != null, MeetingServiceRequest::getMeetingId,
                        MeetingExecutionSupport.optionalId(query.getMeetingId(), "正式会议ID"))
                .eq(StringUtils.hasText(query.getServiceType()), MeetingServiceRequest::getServiceType,
                        MeetingExecutionSupport.normalizeOptional(query.getServiceType(),
                                MeetingExecutionConstants.SERVICE_TYPES, "服务类型", null))
                .eq(StringUtils.hasText(query.getStatus()), MeetingServiceRequest::getStatus,
                        MeetingExecutionSupport.normalizeOptional(query.getStatus(),
                                MeetingExecutionConstants.SERVICE_REQUEST_STATUSES, "服务申请状态", null))
                .eq(query.getRequestedBy() != null, MeetingServiceRequest::getRequestedBy,
                        MeetingExecutionSupport.optionalId(query.getRequestedBy(), "申请人ID"))
                .eq(query.getAssignedTo() != null, MeetingServiceRequest::getAssignedTo,
                        MeetingExecutionSupport.optionalId(query.getAssignedTo(), "执行责任人ID"))
                .orderByDesc(MeetingServiceRequest::getCreatedAt)
                .orderByDesc(MeetingServiceRequest::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(MeetingServiceRequest::getServiceNo, kw)
                    .or().like(MeetingServiceRequest::getServiceDescription, kw));
        }
        IPage<MeetingServiceRequest> source = requestMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingServiceRequestVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public MeetingServiceRequestVO detail(Long companyId, Long id) {
        MeetingServiceRequest current = requireAccessible(companyId, id);
        MeetingServiceRequestVO vo = toVO(current);
        List<MeetingServiceRequestLine> lines = lineMapper.selectList(
                Wrappers.<MeetingServiceRequestLine>lambdaQuery()
                        .eq(MeetingServiceRequestLine::getRequestId, current.getId())
                        .orderByAsc(MeetingServiceRequestLine::getLineNo)
                        .orderByAsc(MeetingServiceRequestLine::getId));
        List<MeetingServiceRequestLineVO> lineVOs = new ArrayList<>();
        if (lines != null) {
            for (MeetingServiceRequestLine line : lines) {
                lineVOs.add(toLineVO(line));
            }
        }
        vo.setLines(lineVOs);
        return vo;
    }

    // ------------------------------------------------------------ 新建 / 编辑

    @Override
    public String create(MeetingServiceRequestUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingExecutionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        MeetingExecutionSupport.rejectManualNumber(request.getServiceNo(), "服务申请单号");
        RequestFields fields = normalizeFields(request);
        List<MeetingServiceRequestLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_CREATE, companyId, null,
                fields, lines);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireMeeting(companyId, fields.meetingId);
        String serviceNo = numberGenerator.next(MeetingExecutionConstants.NUMBER_SERVICE, null);
        if (!StringUtils.hasText(serviceNo)) {
            throw new ServiceException("服务申请单号生成失败");
        }
        MeetingServiceRequest entity = new MeetingServiceRequest();
        entity.setCompanyId(companyId);
        entity.setServiceNo(serviceNo.trim());
        applyFields(entity, fields);
        entity.setRequestedBy(fields.requestedBy == null ? operator.getOperatorId() : fields.requestedBy);
        return String.valueOf(txService.create(entity, lines, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, MeetingServiceRequestUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingExecutionSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        MeetingExecutionSupport.rejectManualNumber(request.getServiceNo(), "服务申请单号");
        RequestFields fields = normalizeFields(request);
        List<MeetingServiceRequestLine> lines = normalizeLines(request.getLines());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprintOf(MeetingExecutionConstants.ACTION_UPDATE, companyId, requestId,
                fields, lines);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(companyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_EDITABLE_STATUSES, "编辑");
        requireMeeting(companyId, fields.meetingId);
        MeetingServiceRequest patch = new MeetingServiceRequest();
        applyFields(patch, fields);
        patch.setRequestedBy(fields.requestedBy == null ? current.getRequestedBy() : fields.requestedBy);
        txService.update(current, patch, lines, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_SUBMIT,
                resolvedCompanyId, requestId, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_SUBMITTABLE_FROM, "提交");
        txService.submit(current, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_CONFIRM,
                resolvedCompanyId, requestId, null, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_CONFIRMABLE_FROM, "确认");
        if (operator.getOperatorId().equals(current.getRequestedBy())) {
            throw new ServiceException("确认人不得为申请人");
        }
        txService.confirm(current, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        MeetingServiceRequestActionRequest req = request == null
                ? new MeetingServiceRequestActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String reason = MeetingExecutionSupport.requireReason(
                MeetingExecutionSupport.firstNonBlank(req.getReason(), req.getChangeReason()), "驳回原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_REJECT,
                resolvedCompanyId, requestId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_REJECTABLE_FROM, "驳回");
        txService.reject(current, reason, operator, key, fingerprint);
    }

    @Override
    public void assign(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        MeetingServiceRequestActionRequest req = request == null
                ? new MeetingServiceRequestActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        Long assignedTo = MeetingExecutionSupport.requireId(req.getAssignedTo(), "执行责任人");
        String reason = MeetingExecutionSupport.textOrNull(req.getReason(),
                MeetingExecutionConstants.REASON_MAX_LEN, "指派说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_ASSIGN,
                resolvedCompanyId, requestId, reason, String.valueOf(assignedTo));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_ASSIGNABLE_FROM, "指派");
        txService.assign(current, assignedTo, reason, operator, key, fingerprint);
    }

    @Override
    public void process(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        MeetingServiceRequestActionRequest req = request == null
                ? new MeetingServiceRequestActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String reason = MeetingExecutionSupport.textOrNull(
                MeetingExecutionSupport.firstNonBlank(req.getReason(), req.getChangeReason()),
                MeetingExecutionConstants.REASON_MAX_LEN, "处理说明");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_PROCESS,
                resolvedCompanyId, requestId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_PROCESSABLE_FROM, "开始处理");
        txService.process(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        MeetingServiceRequestActionRequest req = request == null
                ? new MeetingServiceRequestActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String resultDescription = MeetingExecutionSupport.requireText(
                MeetingExecutionSupport.firstNonBlank(req.getResultDescription(), req.getExecutionResult()),
                "执行结果", MeetingExecutionConstants.RESULT_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_COMPLETE,
                resolvedCompanyId, requestId, resultDescription, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_COMPLETABLE_FROM, "完成");
        txService.complete(current, resultDescription, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey) {
        MeetingServiceRequestActionRequest req = request == null
                ? new MeetingServiceRequestActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        String reason = MeetingExecutionSupport.requireReason(
                MeetingExecutionSupport.firstNonBlank(req.getReason(), req.getChangeReason()), "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = actionFingerprint(MeetingExecutionConstants.ACTION_CANCEL,
                resolvedCompanyId, requestId, reason, null);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingServiceRequest current = requireAccessible(resolvedCompanyId, requestId);
        requireStatus(current.getStatus(), MeetingExecutionConstants.SERVICE_REQUEST_CANCELLABLE_STATUSES, "取消");
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部：访问与校验

    private MeetingServiceRequest requireAccessible(Long companyId, Long id) {
        Long resolvedCompanyId = MeetingExecutionSupport.requireCompany(companyId);
        Long requestId = ValueFormats.requireId(id, "服务申请ID");
        MeetingServiceRequest request = requestMapper.selectById(requestId);
        if (request == null || !resolvedCompanyId.equals(request.getCompanyId())) {
            throw new ServiceException("会议服务申请不存在或无权访问");
        }
        return request;
    }

    private void requireMeeting(Long companyId, Long meetingId) {
        Long resolvedMeetingId = MeetingExecutionSupport.requireId(meetingId, "正式会议");
        MeetingInfo meeting = meetingInfoMapper.selectById(resolvedMeetingId);
        if (meeting == null || !companyId.equals(meeting.getCompanyId())) {
            throw new ServiceException("正式会议不存在或无权访问");
        }
    }

    private static void requireStatus(String status, List<String> allowed, String action) {
        if (status == null || !allowed.contains(status)) {
            throw new ServiceException("会议服务申请当前状态不允许" + action + "：" + status);
        }
    }

    // ------------------------------------------------------------ 内部：字段归一

    private static RequestFields normalizeFields(MeetingServiceRequestUpsertRequest request) {
        RequestFields fields = new RequestFields();
        fields.meetingId = MeetingExecutionSupport.requireId(request.getMeetingId(), "正式会议");
        fields.serviceType = MeetingExecutionSupport.normalizeRequired(request.getServiceType(),
                MeetingExecutionConstants.SERVICE_TYPES, "服务类型");
        fields.requestedBy = MeetingExecutionSupport.optionalId(request.getRequestedBy(), "申请人ID");
        if (request.getRequiredAt() == null) {
            throw new ServiceException("要求完成时间不能为空");
        }
        fields.requiredAt = request.getRequiredAt();
        fields.serviceLocationId = MeetingExecutionSupport.optionalId(request.getServiceLocationId(), "服务地点ID");
        fields.serviceDescription = MeetingExecutionSupport.textOrNull(request.getServiceDescription(),
                MeetingExecutionConstants.DESCRIPTION_MAX_LEN, "服务要求");
        fields.estimatedCost = MeetingExecutionSupport.optionalNotNegative(request.getEstimatedCost(), "预计费用");
        fields.currencyCode = MeetingExecutionSupport.textOrNull(request.getCurrencyCode(),
                MeetingExecutionConstants.CURRENCY_MAX_LEN, "币种");
        return fields;
    }

    private static void applyFields(MeetingServiceRequest entity, RequestFields fields) {
        entity.setMeetingId(fields.meetingId);
        entity.setServiceType(fields.serviceType);
        entity.setRequestedBy(fields.requestedBy);
        entity.setRequiredAt(fields.requiredAt);
        entity.setServiceLocationId(fields.serviceLocationId);
        entity.setServiceDescription(fields.serviceDescription);
        entity.setEstimatedCost(fields.estimatedCost);
        entity.setCurrencyCode(fields.currencyCode);
    }

    private static List<MeetingServiceRequestLine> normalizeLines(List<MeetingServiceRequestLineRequest> rawLines) {
        List<MeetingServiceRequestLine> result = new ArrayList<>();
        if (rawLines == null) {
            return result;
        }
        Set<Integer> usedLineNos = new HashSet<>();
        int position = 1;
        for (MeetingServiceRequestLineRequest raw : rawLines) {
            if (raw == null) {
                throw new ServiceException("服务申请明细不能为空行");
            }
            Integer lineNo = raw.getLineNo();
            if (lineNo == null) {
                lineNo = position;
                while (usedLineNos.contains(lineNo)) {
                    lineNo++;
                }
            } else if (lineNo <= 0) {
                throw new ServiceException("服务申请明细行号必须大于 0");
            }
            if (!usedLineNos.add(lineNo)) {
                throw new ServiceException("服务申请明细行号重复：" + lineNo);
            }
            MeetingServiceRequestLine line = new MeetingServiceRequestLine();
            line.setLineNo(lineNo);
            line.setItemType(MeetingExecutionSupport.normalizeRequired(raw.getItemType(),
                    MeetingExecutionConstants.SERVICE_ITEM_TYPES, "明细类型"));
            line.setResourceId(MeetingExecutionSupport.optionalId(raw.getResourceId(), "资源ID"));
            line.setItemName(MeetingExecutionSupport.requireText(raw.getItemName(), "项目名称",
                    MeetingExecutionConstants.ITEM_NAME_MAX_LEN));
            line.setSpecification(MeetingExecutionSupport.textOrNull(raw.getSpecification(),
                    MeetingExecutionConstants.SPECIFICATION_MAX_LEN, "规格"));
            line.setQuantity(raw.getQuantity() == null ? BigDecimal.ONE
                    : ValueFormats.requirePositive(raw.getQuantity(), "数量"));
            line.setUnitCode(MeetingExecutionSupport.textOrNull(raw.getUnitCode(),
                    MeetingExecutionConstants.UNIT_CODE_MAX_LEN, "单位"));
            line.setEstimatedUnitPrice(MeetingExecutionSupport.optionalNotNegative(
                    raw.getEstimatedUnitPrice(), "预计单价"));
            line.setActualAmount(MeetingExecutionSupport.optionalNotNegative(
                    raw.getActualAmount(), "实际金额"));
            line.setRemark(MeetingExecutionSupport.textOrNull(raw.getRemark(),
                    MeetingExecutionConstants.LINE_REMARK_MAX_LEN, "明细备注"));
            result.add(line);
            position++;
        }
        return result;
    }

    // ------------------------------------------------------------ 内部：指纹与映射

    private static String fingerprintOf(String action, Long companyId, Long requestId,
                                        RequestFields fields, List<MeetingServiceRequestLine> lines) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(requestId));
        parts.add(MeetingExecutionSupport.str(fields.meetingId));
        parts.add(fields.serviceType);
        parts.add(MeetingExecutionSupport.str(fields.requestedBy));
        parts.add(MeetingExecutionSupport.fp(fields.requiredAt));
        parts.add(MeetingExecutionSupport.str(fields.serviceLocationId));
        parts.add(fields.serviceDescription);
        parts.add(ValueFormats.decimal(fields.estimatedCost));
        parts.add(fields.currencyCode);
        parts.add("LINES:" + lines.size());
        for (MeetingServiceRequestLine line : lines) {
            parts.add("L");
            parts.add(MeetingExecutionSupport.str(line.getLineNo()));
            parts.add(line.getItemType());
            parts.add(MeetingExecutionSupport.str(line.getResourceId()));
            parts.add(line.getItemName());
            parts.add(line.getSpecification());
            parts.add(ValueFormats.decimal(line.getQuantity()));
            parts.add(line.getUnitCode());
            parts.add(ValueFormats.decimal(line.getEstimatedUnitPrice()));
            parts.add(ValueFormats.decimal(line.getActualAmount()));
            parts.add(line.getRemark());
        }
        return RequestFingerprint.of(parts);
    }

    private static String actionFingerprint(String action, Long companyId, Long requestId,
                                            String reasonOrResult, String extra) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(MeetingExecutionSupport.str(companyId));
        parts.add(MeetingExecutionSupport.str(requestId));
        parts.add(reasonOrResult);
        parts.add(extra);
        return RequestFingerprint.of(parts);
    }

    private MeetingServiceRequestVO toVO(MeetingServiceRequest entity) {
        MeetingServiceRequestVO vo = new MeetingServiceRequestVO();
        vo.setId(ValueFormats.id(entity.getId()));
        vo.setCompanyId(ValueFormats.id(entity.getCompanyId()));
        vo.setServiceNo(entity.getServiceNo());
        vo.setMeetingId(ValueFormats.id(entity.getMeetingId()));
        vo.setServiceType(entity.getServiceType());
        vo.setRequestedBy(ValueFormats.id(entity.getRequestedBy()));
        vo.setRequiredAt(ValueFormats.dateTime(entity.getRequiredAt()));
        vo.setServiceLocationId(ValueFormats.id(entity.getServiceLocationId()));
        vo.setServiceDescription(entity.getServiceDescription());
        vo.setEstimatedCost(ValueFormats.decimal(entity.getEstimatedCost()));
        vo.setCurrencyCode(entity.getCurrencyCode());
        vo.setStatus(entity.getStatus());
        vo.setAssignedTo(ValueFormats.id(entity.getAssignedTo()));
        vo.setConfirmedBy(ValueFormats.id(entity.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(entity.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(entity.getCompletedAt()));
        vo.setResultDescription(entity.getResultDescription());
        vo.setCreatedAt(ValueFormats.dateTime(entity.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(entity.getUpdatedAt()));
        return vo;
    }

    private static MeetingServiceRequestLineVO toLineVO(MeetingServiceRequestLine line) {
        MeetingServiceRequestLineVO vo = new MeetingServiceRequestLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setRequestId(ValueFormats.id(line.getRequestId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemType(line.getItemType());
        vo.setResourceId(ValueFormats.id(line.getResourceId()));
        vo.setItemName(line.getItemName());
        vo.setSpecification(line.getSpecification());
        vo.setQuantity(ValueFormats.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setEstimatedUnitPrice(ValueFormats.decimal(line.getEstimatedUnitPrice()));
        vo.setActualAmount(ValueFormats.decimal(line.getActualAmount()));
        vo.setRemark(line.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    /** 主档归一字段载体（与幂等指纹共用同一组值）。 */
    private static final class RequestFields {
        private Long meetingId;
        private String serviceType;
        private Long requestedBy;
        private LocalDateTime requiredAt;
        private Long serviceLocationId;
        private String serviceDescription;
        private BigDecimal estimatedCost;
        private String currencyCode;
    }
}
