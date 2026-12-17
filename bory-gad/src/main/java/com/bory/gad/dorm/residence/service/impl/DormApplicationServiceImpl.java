package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.dto.DormApplicationActionRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationQuery;
import com.bory.gad.dorm.residence.dto.DormApplicationUpsertRequest;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import com.bory.gad.dorm.residence.mapper.DormApplicationMapper;
import com.bory.gad.dorm.residence.service.IDormApplicationService;
import com.bory.gad.dorm.residence.vo.DormApplicationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 住宿申请编排：DRAFT 可编辑、SUBMITTED 人工确认（APPROVED→CONFIRMED / REJECTED→REJECTED /
 * RETURNED→DRAFT）、CONFIRMED 可分配或取消（存在有效入住分配时禁止取消）、REJECTED 可重新提交或取消；
 * 单号仅由事务内发号规则生成，拒绝手工指定。
 */
@Service
public class DormApplicationServiceImpl implements IDormApplicationService {

    private static final String BIZ = DormResidenceConstants.BIZ_APPLICATION;

    private final DormApplicationTxService txService;

    private final DormApplicationMapper applicationMapper;

    private final DormAllocationMapper allocationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormApplicationServiceImpl(DormApplicationTxService txService,
                                      DormApplicationMapper applicationMapper,
                                      DormAllocationMapper allocationMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.allocationMapper = allocationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormApplicationVO> page(DormApplicationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormApplication>lambdaQuery()
                .eq(DormApplication::getCompanyId, companyId)
                .eq(query.getEmployeeId() != null, DormApplication::getEmployeeId, query.getEmployeeId())
                .eq(query.getDepartmentId() != null, DormApplication::getDepartmentId, query.getDepartmentId())
                .eq(StringUtils.hasText(query.getStatus()), DormApplication::getStatus,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormResidenceConstants.APPLICATION_STATUSES, "申请状态"))
                .eq(StringUtils.hasText(query.getApplicationType()), DormApplication::getApplicationType,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getApplicationType(),
                                DormResidenceConstants.APPLICATION_TYPES, "申请类型"))
                .eq(StringUtils.hasText(query.getGender()), DormApplication::getGender,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getGender(),
                                DormBaseConstants.GENDER_POLICIES, "性别"))
                .eq(query.getRequestedBuildingId() != null, DormApplication::getRequestedBuildingId,
                        query.getRequestedBuildingId())
                .ge(query.getRequestedCheckinFrom() != null, DormApplication::getRequestedCheckinDate,
                        query.getRequestedCheckinFrom())
                .le(query.getRequestedCheckinTo() != null, DormApplication::getRequestedCheckinDate,
                        query.getRequestedCheckinTo())
                .orderByDesc(DormApplication::getCreatedAt)
                .orderByDesc(DormApplication::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormApplication::getApplicationNo, keyword)
                    .or().like(DormApplication::getEmployeeName, keyword));
        }
        IPage<DormApplication> source = applicationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormApplication> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormApplicationVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long applicationId = ValueFormats.requireId(id, "住宿申请ID");
        return toVO(requireAccessible(resolvedCompanyId, applicationId));
    }

    @Override
    public String create(DormApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        DormResidenceSupport.rejectManualNumber(request.getApplicationNo(), "住宿申请编号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_CREATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DormApplication application = new DormApplication();
        application.setCompanyId(companyId);
        applyFields(application, fields);
        Long id = txService.create(application, reason, operator, key, fingerprint);
        return String.valueOf(id);
    }

    @Override
    public void update(Long id, DormApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormResidenceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long applicationId = ValueFormats.requireId(id, "住宿申请ID");
        DormResidenceSupport.rejectManualNumber(request.getApplicationNo(), "住宿申请编号");
        Fields fields = normalizeFields(request);
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_UPDATE_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormResidenceConstants.ACTION_UPDATE, companyId, applicationId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormApplication current = requireAccessible(companyId, applicationId);
        if (!DormResidenceConstants.APPLICATION_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的住宿申请可修改");
        }
        DormApplication patch = new DormApplication();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setApplicationNo(current.getApplicationNo());
        patch.setStatus(current.getStatus());
        patch.setSubmittedAt(current.getSubmittedAt());
        patch.setConfirmedBy(current.getConfirmedBy());
        patch.setConfirmedAt(current.getConfirmedAt());
        patch.setConfirmResult(current.getConfirmResult());
        patch.setConfirmComment(current.getConfirmComment());
        patch.setCreatedBy(current.getCreatedBy());
        patch.setCreatedAt(current.getCreatedAt());
        patch.setUpdatedAt(current.getUpdatedAt());
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "住宿申请ID");
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_SUBMIT_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_SUBMIT,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(applicationId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormApplication current = requireAccessible(resolvedCompanyId, applicationId);
        if (!DormResidenceConstants.canTransitApplication(current.getStatus(),
                DormResidenceConstants.APPLICATION_STATUS_SUBMITTED)) {
            throw new ServiceException("当前状态不允许提交住宿申请");
        }
        txService.submit(current, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, DormApplicationConfirmRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "住宿申请ID");
        String confirmResult = DormResidenceSupport.normalizeRequired(
                DormResidenceSupport.firstNonBlank(request.getConfirmResult(), request.getReviewResult()),
                DormResidenceConstants.REVIEW_RESULTS, "确认结果");
        String confirmComment = ValueFormats.trimToNull(
                DormResidenceSupport.firstNonBlank(request.getConfirmComment(), request.getReviewComment()),
                DormResidenceConstants.COMMENT_MAX_LEN, "确认备注");
        String reason = DormResidenceConstants.DEFAULT_APPLICATION_CONFIRM_REASON;
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CONFIRM,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(applicationId),
                confirmResult, confirmComment));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormApplication current = requireAccessible(resolvedCompanyId, applicationId);
        if (!DormResidenceConstants.APPLICATION_STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交(SUBMITTED)的住宿申请可确认");
        }
        txService.confirm(current, confirmResult, confirmComment, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, DormApplicationActionRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormResidenceSupport.resolveCompany(companyId, request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long applicationId = ValueFormats.requireId(id, "住宿申请ID");
        String reason = DormResidenceSupport.reasonOrDefault(request.getReason(),
                DormResidenceConstants.DEFAULT_APPLICATION_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormResidenceConstants.ACTION_CANCEL,
                DormResidenceSupport.str(resolvedCompanyId), DormResidenceSupport.str(applicationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormApplication current = requireAccessible(resolvedCompanyId, applicationId);
        if (!DormResidenceConstants.canTransitApplication(current.getStatus(),
                DormResidenceConstants.APPLICATION_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态不允许取消住宿申请");
        }
        if (DormResidenceConstants.APPLICATION_STATUS_CONFIRMED.equals(current.getStatus())) {
            Long active = allocationMapper.selectCount(Wrappers.<DormAllocation>lambdaQuery()
                    .eq(DormAllocation::getCompanyId, resolvedCompanyId)
                    .eq(DormAllocation::getApplicationId, applicationId)
                    .in(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_ACTIVE_STATUSES));
            if (active != null && active > 0L) {
                throw new ServiceException("住宿申请已存在有效入住分配，不能取消");
            }
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormApplication requireAccessible(Long companyId, Long applicationId) {
        DormApplication application = applicationMapper.selectById(applicationId);
        if (application == null || !companyId.equals(application.getCompanyId())) {
            throw new ServiceException("住宿申请不存在或无权访问");
        }
        return application;
    }

    private static Fields normalizeFields(DormApplicationUpsertRequest request) {
        Fields fields = new Fields();
        fields.employeeId = ValueFormats.requireId(request.getEmployeeId(), "员工ID");
        fields.employeeName = ValueFormats.requireText(request.getEmployeeName(), "员工姓名",
                DormResidenceConstants.EMPLOYEE_NAME_MAX_LEN);
        DormResidenceSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
        fields.departmentId = request.getDepartmentId();
        fields.departmentName = ValueFormats.trimToNull(request.getDepartmentName(),
                DormResidenceConstants.DEPARTMENT_NAME_MAX_LEN, "部门名称");
        fields.employeeType = ValueFormats.trimToNull(request.getEmployeeType(),
                DormResidenceConstants.EMPLOYEE_TYPE_MAX_LEN, "员工类型");
        fields.gender = DormResidenceSupport.normalizeOptionalOrNull(request.getGender(),
                DormBaseConstants.GENDER_POLICIES, "性别");
        fields.applicationType = DormResidenceSupport.normalizeRequired(request.getApplicationType(),
                DormResidenceConstants.APPLICATION_TYPES, "申请类型");
        DormResidenceSupport.checkOptionalId(request.getRequestedBuildingId(), "意向楼栋ID");
        fields.requestedBuildingId = request.getRequestedBuildingId();
        DormResidenceSupport.checkOptionalId(request.getRequestedRoomTypeId(), "意向房型ID");
        fields.requestedRoomTypeId = request.getRequestedRoomTypeId();
        fields.requestedCheckinDate = request.getRequestedCheckinDate();
        fields.requestedCheckoutDate = request.getRequestedCheckoutDate();
        if (fields.requestedCheckinDate != null && fields.requestedCheckoutDate != null
                && fields.requestedCheckoutDate.isBefore(fields.requestedCheckinDate)) {
            throw new ServiceException("预计退宿日期不能早于预计入住日期");
        }
        fields.applicationReason = ValueFormats.trimToNull(request.getApplicationReason(),
                DormResidenceConstants.REASON_MAX_LEN, "申请原因");
        fields.emergencyContact = ValueFormats.trimToNull(request.getEmergencyContact(),
                DormResidenceConstants.CONTACT_MAX_LEN, "紧急联系人");
        fields.emergencyMobile = ValueFormats.trimToNull(request.getEmergencyMobile(),
                DormResidenceConstants.MOBILE_MAX_LEN, "紧急联系电话");
        return fields;
    }

    private static void applyFields(DormApplication application, Fields fields) {
        application.setEmployeeId(fields.employeeId);
        application.setEmployeeName(fields.employeeName);
        application.setDepartmentId(fields.departmentId);
        application.setDepartmentName(fields.departmentName);
        application.setEmployeeType(fields.employeeType);
        application.setGender(fields.gender);
        application.setApplicationType(fields.applicationType);
        application.setRequestedBuildingId(fields.requestedBuildingId);
        application.setRequestedRoomTypeId(fields.requestedRoomTypeId);
        application.setRequestedCheckinDate(fields.requestedCheckinDate);
        application.setRequestedCheckoutDate(fields.requestedCheckoutDate);
        application.setApplicationReason(fields.applicationReason);
        application.setEmergencyContact(fields.emergencyContact);
        application.setEmergencyMobile(fields.emergencyMobile);
    }

    private static String fingerprint(String action, Long companyId, Long applicationId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormResidenceSupport.str(companyId),
                DormResidenceSupport.str(applicationId), DormResidenceSupport.str(fields.employeeId),
                fields.employeeName, DormResidenceSupport.str(fields.departmentId), fields.departmentName,
                fields.employeeType, fields.gender, fields.applicationType,
                DormResidenceSupport.str(fields.requestedBuildingId),
                DormResidenceSupport.str(fields.requestedRoomTypeId),
                dateStr(fields.requestedCheckinDate), dateStr(fields.requestedCheckoutDate),
                fields.applicationReason, fields.emergencyContact, fields.emergencyMobile, reason));
    }

    private static String dateStr(LocalDate value) {
        return DormResidenceSupport.date(value);
    }

    private DormApplicationVO toVO(DormApplication application) {
        DormApplicationVO vo = new DormApplicationVO();
        vo.setId(ValueFormats.id(application.getId()));
        vo.setCompanyId(ValueFormats.id(application.getCompanyId()));
        vo.setApplicationNo(application.getApplicationNo());
        vo.setEmployeeId(ValueFormats.id(application.getEmployeeId()));
        vo.setEmployeeName(application.getEmployeeName());
        vo.setDepartmentId(ValueFormats.id(application.getDepartmentId()));
        vo.setDepartmentName(application.getDepartmentName());
        vo.setEmployeeType(application.getEmployeeType());
        vo.setGender(application.getGender());
        vo.setApplicationType(application.getApplicationType());
        vo.setRequestedBuildingId(ValueFormats.id(application.getRequestedBuildingId()));
        vo.setRequestedRoomTypeId(ValueFormats.id(application.getRequestedRoomTypeId()));
        vo.setRequestedCheckinDate(DormResidenceSupport.date(application.getRequestedCheckinDate()));
        vo.setRequestedCheckoutDate(DormResidenceSupport.date(application.getRequestedCheckoutDate()));
        vo.setApplicationReason(application.getApplicationReason());
        vo.setEmergencyContact(application.getEmergencyContact());
        vo.setEmergencyMobile(application.getEmergencyMobile());
        vo.setStatus(application.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(application.getSubmittedAt()));
        vo.setConfirmedBy(ValueFormats.id(application.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(application.getConfirmedAt()));
        vo.setConfirmResult(application.getConfirmResult());
        vo.setConfirmComment(application.getConfirmComment());
        vo.setCreatedBy(ValueFormats.id(application.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(application.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(application.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long employeeId;
        private String employeeName;
        private Long departmentId;
        private String departmentName;
        private String employeeType;
        private String gender;
        private String applicationType;
        private Long requestedBuildingId;
        private Long requestedRoomTypeId;
        private LocalDate requestedCheckinDate;
        private LocalDate requestedCheckoutDate;
        private String applicationReason;
        private String emergencyContact;
        private String emergencyMobile;
    }
}
