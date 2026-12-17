package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormException;
import com.bory.gad.dorm.daily.dto.DormExceptionActionRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionAssignRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionQuery;
import com.bory.gad.dorm.daily.dto.DormExceptionResolveRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormExceptionMapper;
import com.bory.gad.dorm.daily.service.IDormExceptionService;
import com.bory.gad.dorm.daily.vo.DormExceptionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 宿舍业务异常记录编排。
 *
 * <p>状态机：OPEN→(assign)PROCESSING(可重新指派)→(resolve)RESOLVED→(verify)CLOSED；
 * 仅 OPEN/PROCESSING 可编辑；解决仅允许 PROCESSING；复核关闭仅允许 RESOLVED 且复核人不得为处理人；
 * CLOSED 为终态。
 */
@Service
public class DormExceptionServiceImpl implements IDormExceptionService {

    private static final String BIZ = DormDailyConstants.BIZ_EXCEPTION;

    private final DormExceptionTxService txService;

    private final DormExceptionMapper exceptionMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormExceptionServiceImpl(DormExceptionTxService txService,
                                    DormExceptionMapper exceptionMapper,
                                    DormBuildingMapper buildingMapper,
                                    DormRoomMapper roomMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.exceptionMapper = exceptionMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormExceptionVO> page(DormExceptionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormDailySupport.requireCompany(query.getCompanyId());
        long pageNum = DormDailySupport.pageNum(query.getPageNum());
        long pageSize = DormDailySupport.pageSize(query.getPageSize());
        Page<DormException> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormException>lambdaQuery()
                .eq(DormException::getCompanyId, companyId)
                .eq(query.getSourceId() != null, DormException::getSourceId, query.getSourceId())
                .eq(query.getEmployeeId() != null, DormException::getEmployeeId, query.getEmployeeId())
                .eq(query.getBuildingId() != null, DormException::getBuildingId, query.getBuildingId())
                .eq(query.getRoomId() != null, DormException::getRoomId, query.getRoomId())
                .eq(query.getAssignedTo() != null, DormException::getAssignedTo, query.getAssignedTo())
                .eq(StringUtils.hasText(query.getExceptionType()), DormException::getExceptionType,
                        DormDailySupport.normalizeOptionalOrNull(query.getExceptionType(),
                                DormDailyConstants.EXCEPTION_TYPES, "异常类型"))
                .eq(StringUtils.hasText(query.getSourceType()), DormException::getSourceType,
                        DormDailySupport.normalizeOptionalOrNull(query.getSourceType(),
                                DormDailyConstants.SOURCE_TYPES, "来源类型"))
                .eq(StringUtils.hasText(query.getSeverity()), DormException::getSeverity,
                        DormDailySupport.normalizeOptionalOrNull(query.getSeverity(),
                                DormDailyConstants.SEVERITIES, "严重程度"))
                .eq(StringUtils.hasText(query.getStatus()), DormException::getStatus,
                        DormDailySupport.normalizeOptionalOrNull(query.getStatus(),
                                DormDailyConstants.EXCEPTION_STATUSES, "异常状态"))
                .ge(query.getOccurredFrom() != null, DormException::getOccurredAt, query.getOccurredFrom())
                .le(query.getOccurredTo() != null, DormException::getOccurredAt, query.getOccurredTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormException::getExceptionNo, keyword)
                    .or().like(DormException::getDescription, keyword));
        }
        wrapper.orderByDesc(DormException::getOccurredAt).orderByDesc(DormException::getId);
        IPage<DormException> source = exceptionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormExceptionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormException> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormExceptionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormDailySupport.requireCompany(companyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        return toVO(requireAccessible(resolvedCompanyId, exceptionId));
    }

    @Override
    public String create(DormExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormDailySupport.rejectManualNumber(request.getExceptionNo(), "异常记录编号");
        Fields fields = normalizeFields(request);
        Long reportedBy = DormDailySupport.resolveOperatorActor(request.getReportedBy(),
                operator.getOperatorId(), "上报人");
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_EXCEPTION_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_CREATE, companyId, null, fields,
                reportedBy, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateLocation(companyId, fields.buildingId, fields.roomId);

        DormException exception = new DormException();
        exception.setCompanyId(companyId);
        applyFields(exception, fields);
        exception.setReportedBy(reportedBy);
        Long id = txService.create(exception, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormExceptionUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        DormDailySupport.rejectManualNumber(request.getExceptionNo(), "异常记录编号");
        Fields fields = normalizeFields(request);
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_EXCEPTION_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormDailyConstants.ACTION_UPDATE, companyId, exceptionId, fields,
                null, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormException current = requireAccessible(companyId, exceptionId);
        if (!DormDailyConstants.isExceptionEditable(current.getStatus())) {
            throw new ServiceException("仅待处理(OPEN)或处理中(PROCESSING)状态的异常记录可修改");
        }
        if (request.getReportedBy() != null) {
            DormDailySupport.checkOptionalId(request.getReportedBy(), "上报人");
            if (!request.getReportedBy().equals(current.getReportedBy())) {
                throw new ServiceException("上报人不允许修改");
            }
        }
        if (DormDailyConstants.EXCEPTION_STATUS_PROCESSING.equals(current.getStatus())
                && fields.assignedTo == null) {
            throw new ServiceException("处理中(PROCESSING)的异常记录必须保留处理责任人");
        }
        validateLocation(companyId, fields.buildingId, fields.roomId);
        DormException patch = copyException(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void assign(Long companyId, Long id, DormExceptionAssignRequest request, String rawKey) {
        DormExceptionAssignRequest req = request == null ? new DormExceptionAssignRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        Long assignedTo = ValueFormats.requireId(req.getAssignedTo(), "处理责任人");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_EXCEPTION_ASSIGN_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_ASSIGN,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(exceptionId),
                DormDailySupport.str(assignedTo), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (DormDailyConstants.EXCEPTION_STATUS_RESOLVED.equals(current.getStatus())) {
            throw new ServiceException("已解决(RESOLVED)的异常记录不允许指派");
        }
        if (DormDailyConstants.EXCEPTION_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("已关闭(CLOSED)的异常记录不允许指派");
        }
        if (!DormDailyConstants.EXCEPTION_STATUS_OPEN.equals(current.getStatus())
                && !DormDailyConstants.EXCEPTION_STATUS_PROCESSING.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许指派异常记录处理责任人");
        }
        DormException patch = copyException(current);
        patch.setAssignedTo(assignedTo);
        txService.assign(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void resolve(Long companyId, Long id, DormExceptionResolveRequest request, String rawKey) {
        DormExceptionResolveRequest req = request == null ? new DormExceptionResolveRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String resolution = ValueFormats.requireText(req.getResolution(), "解决说明",
                DormDailyConstants.RESOLUTION_MAX_LEN);
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_EXCEPTION_RESOLVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_RESOLVE,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(exceptionId),
                resolution, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (DormDailyConstants.EXCEPTION_STATUS_RESOLVED.equals(current.getStatus())) {
            throw new ServiceException("异常记录已解决，不允许重复解决");
        }
        if (!DormDailyConstants.EXCEPTION_STATUS_PROCESSING.equals(current.getStatus())) {
            throw new ServiceException("仅处理中(PROCESSING)状态的异常记录可解决");
        }
        Long operatorId = operator.getOperatorId();
        DormException patch = copyException(current);
        patch.setResolution(resolution);
        patch.setResolvedBy(operatorId);
        patch.setResolvedAt(LocalDateTime.now());
        txService.resolve(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyId, Long id, DormExceptionActionRequest request, String rawKey) {
        DormExceptionActionRequest req = request == null ? new DormExceptionActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormDailySupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long exceptionId = ValueFormats.requireId(id, "异常记录ID");
        String reason = DormDailySupport.reasonOrDefault(req.getReason(),
                DormDailyConstants.DEFAULT_EXCEPTION_VERIFY_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormDailyConstants.ACTION_VERIFY,
                DormDailySupport.str(resolvedCompanyId), DormDailySupport.str(exceptionId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormException current = requireAccessible(resolvedCompanyId, exceptionId);
        if (DormDailyConstants.EXCEPTION_STATUS_CLOSED.equals(current.getStatus())) {
            throw new ServiceException("异常记录已关闭，不允许重复关闭");
        }
        if (!DormDailyConstants.EXCEPTION_STATUS_RESOLVED.equals(current.getStatus())) {
            throw new ServiceException("仅已解决(RESOLVED)状态的异常记录可复核关闭");
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getResolvedBy())) {
            throw new ServiceException("复核人不得为处理人");
        }
        DormException patch = copyException(current);
        patch.setVerifiedBy(operatorId);
        patch.setVerifiedAt(LocalDateTime.now());
        txService.verify(current, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormException requireAccessible(Long companyId, Long exceptionId) {
        DormException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null || !companyId.equals(exception.getCompanyId())) {
            throw new ServiceException("宿舍业务异常记录不存在或无权访问");
        }
        return exception;
    }

    private void validateLocation(Long companyId, Long buildingId, Long roomId) {
        if (buildingId != null) {
            DormBuilding building = buildingMapper.selectById(buildingId);
            if (building == null || !companyId.equals(building.getCompanyId())) {
                throw new ServiceException("楼栋不存在或无权访问");
            }
        }
        if (roomId != null) {
            DormRoom room = roomMapper.selectById(roomId);
            if (room == null || !companyId.equals(room.getCompanyId())) {
                throw new ServiceException("房间不存在或无权访问");
            }
            if (buildingId != null && !buildingId.equals(room.getBuildingId())) {
                throw new ServiceException("房间不属于所选楼栋");
            }
        }
    }

    private static Fields normalizeFields(DormExceptionUpsertRequest request) {
        Fields fields = new Fields();
        fields.exceptionType = DormDailySupport.normalizeRequired(request.getExceptionType(),
                DormDailyConstants.EXCEPTION_TYPES, "异常类型");
        fields.sourceType = DormDailySupport.normalizeOptionalOrNull(request.getSourceType(),
                DormDailyConstants.SOURCE_TYPES, "来源类型");
        DormDailySupport.checkOptionalId(request.getSourceId(), "来源单据ID");
        fields.sourceId = request.getSourceId();
        DormDailySupport.checkOptionalId(request.getEmployeeId(), "员工ID");
        fields.employeeId = request.getEmployeeId();
        DormDailySupport.checkOptionalId(request.getBuildingId(), "楼栋ID");
        fields.buildingId = request.getBuildingId();
        DormDailySupport.checkOptionalId(request.getRoomId(), "房间ID");
        fields.roomId = request.getRoomId();
        String severity = DormDailySupport.normalizeOptionalOrNull(request.getSeverity(),
                DormDailyConstants.SEVERITIES, "严重程度");
        fields.severity = severity == null ? DormDailyConstants.SEVERITY_MEDIUM : severity;
        fields.description = ValueFormats.requireText(request.getDescription(), "异常描述",
                DormDailyConstants.DESCRIPTION_MAX_LEN);
        if (request.getOccurredAt() == null) {
            throw new ServiceException("发生时间不能为空");
        }
        fields.occurredAt = request.getOccurredAt();
        DormDailySupport.checkOptionalId(request.getAssignedTo(), "处理责任人");
        fields.assignedTo = request.getAssignedTo();
        return fields;
    }

    private static void applyFields(DormException entity, Fields fields) {
        entity.setExceptionType(fields.exceptionType);
        entity.setSourceType(fields.sourceType);
        entity.setSourceId(fields.sourceId);
        entity.setEmployeeId(fields.employeeId);
        entity.setBuildingId(fields.buildingId);
        entity.setRoomId(fields.roomId);
        entity.setSeverity(fields.severity);
        entity.setDescription(fields.description);
        entity.setOccurredAt(fields.occurredAt);
        entity.setAssignedTo(fields.assignedTo);
    }

    private static DormException copyException(DormException source) {
        DormException copy = new DormException();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setExceptionNo(source.getExceptionNo());
        copy.setExceptionType(source.getExceptionType());
        copy.setSourceType(source.getSourceType());
        copy.setSourceId(source.getSourceId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setSeverity(source.getSeverity());
        copy.setDescription(source.getDescription());
        copy.setOccurredAt(source.getOccurredAt());
        copy.setReportedBy(source.getReportedBy());
        copy.setAssignedTo(source.getAssignedTo());
        copy.setStatus(source.getStatus());
        copy.setResolution(source.getResolution());
        copy.setResolvedBy(source.getResolvedBy());
        copy.setResolvedAt(source.getResolvedAt());
        copy.setVerifiedBy(source.getVerifiedBy());
        copy.setVerifiedAt(source.getVerifiedAt());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private static String fingerprint(String action, Long companyId, Long exceptionId, Fields fields,
                                      Long reportedBy, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action,
                DormDailySupport.str(companyId), DormDailySupport.str(exceptionId),
                fields.exceptionType, fields.sourceType, DormDailySupport.str(fields.sourceId),
                DormDailySupport.str(fields.employeeId), DormDailySupport.str(fields.buildingId),
                DormDailySupport.str(fields.roomId), fields.severity, fields.description,
                DormDailySupport.dateTime(fields.occurredAt),
                DormDailySupport.str(fields.assignedTo), DormDailySupport.str(reportedBy), reason));
    }

    private DormExceptionVO toVO(DormException exception) {
        DormExceptionVO vo = new DormExceptionVO();
        vo.setId(ValueFormats.id(exception.getId()));
        vo.setCompanyId(ValueFormats.id(exception.getCompanyId()));
        vo.setExceptionNo(exception.getExceptionNo());
        vo.setExceptionType(exception.getExceptionType());
        vo.setSourceType(exception.getSourceType());
        vo.setSourceId(ValueFormats.id(exception.getSourceId()));
        vo.setEmployeeId(ValueFormats.id(exception.getEmployeeId()));
        vo.setBuildingId(ValueFormats.id(exception.getBuildingId()));
        vo.setRoomId(ValueFormats.id(exception.getRoomId()));
        vo.setSeverity(exception.getSeverity());
        vo.setDescription(exception.getDescription());
        vo.setOccurredAt(ValueFormats.dateTime(exception.getOccurredAt()));
        vo.setReportedBy(ValueFormats.id(exception.getReportedBy()));
        vo.setAssignedTo(ValueFormats.id(exception.getAssignedTo()));
        vo.setStatus(exception.getStatus());
        vo.setResolution(exception.getResolution());
        vo.setResolvedBy(ValueFormats.id(exception.getResolvedBy()));
        vo.setResolvedAt(ValueFormats.dateTime(exception.getResolvedAt()));
        vo.setVerifiedBy(ValueFormats.id(exception.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(exception.getVerifiedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(exception.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(exception.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String exceptionType;
        private String sourceType;
        private Long sourceId;
        private Long employeeId;
        private Long buildingId;
        private Long roomId;
        private String severity;
        private String description;
        private LocalDateTime occurredAt;
        private Long assignedTo;
    }
}
