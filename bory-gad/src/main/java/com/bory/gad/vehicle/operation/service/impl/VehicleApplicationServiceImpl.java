package com.bory.gad.vehicle.operation.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
import com.bory.gad.vehicle.operation.constants.VehicleApplicationConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationQuery;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationReviewRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationReviewMapper;
import com.bory.gad.vehicle.operation.service.IVehicleApplicationService;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationDetailVO;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationReviewVO;
import com.bory.gad.vehicle.operation.vo.VehicleApplicationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 公务用车申请编排（gad_vehicle_application / gad_vehicle_application_review）。
 *
 * <p>状态流转：DRAFT → SUBMITTED → UNDER_REVIEW/APPROVED/REJECTED/DRAFT（退回）；
 * SUBMITTED/UNDER_REVIEW → WITHDRAWN（仅申请人本人）；DRAFT/SUBMITTED/UNDER_REVIEW/APPROVED → CANCELLED；
 * APPROVED → DISPATCHED（由派车确认联动）→ COMPLETED（由派车完成联动）。
 * 审核角色分离（业务规则 09.5 #5）：申请人（applicant_id）与制单人（created_by）均不得审核自己的申请；
 * 每条审核记录写入 review_snapshot 快照，(application_id, review_level) 唯一。
 */
@Service
public class VehicleApplicationServiceImpl implements IVehicleApplicationService {

    private static final Logger log = LoggerFactory.getLogger(VehicleApplicationServiceImpl.class);

    private static final String BIZ = VehicleApplicationTxService.BIZ;

    private final VehicleApplicationTxService txService;

    private final VehicleApplicationReviewMapper reviewMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final ObjectMapper objectMapper;

    public VehicleApplicationServiceImpl(VehicleApplicationTxService txService,
                                         VehicleApplicationReviewMapper reviewMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver,
                                         BusinessNumberGenerator numberGenerator,
                                         ObjectMapper objectMapper) {
        this.txService = txService;
        this.reviewMapper = reviewMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleApplicationVO> page(VehicleApplicationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleApplication>lambdaQuery()
                .eq(VehicleApplication::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleApplication::getSiteId, query.getSiteId())
                .eq(query.getApplicantId() != null, VehicleApplication::getApplicantId, query.getApplicantId())
                .eq(StringUtils.hasText(query.getApplicationType()), VehicleApplication::getApplicationType,
                        upperOrNull(query.getApplicationType()))
                .eq(StringUtils.hasText(query.getApplicationStatus()), VehicleApplication::getApplicationStatus,
                        upperOrNull(query.getApplicationStatus()))
                .ge(query.getPlannedDepartureFrom() != null, VehicleApplication::getPlannedDepartureAt,
                        query.getPlannedDepartureFrom())
                .le(query.getPlannedDepartureTo() != null, VehicleApplication::getPlannedDepartureAt,
                        query.getPlannedDepartureTo())
                .orderByDesc(VehicleApplication::getCreatedAt)
                .orderByDesc(VehicleApplication::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleApplication::getApplicationNo, kw).or()
                    .like(VehicleApplication::getApplicantName, kw).or()
                    .like(VehicleApplication::getTravelPurpose, kw));
        }
        IPage<VehicleApplication> source = txService.selectPage(page, wrapper);
        Page<VehicleApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleApplicationDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        VehicleApplication application = requireApplication(company, id);
        VehicleApplicationDetailVO vo = new VehicleApplicationDetailVO();
        fillVO(vo, application);
        List<VehicleApplicationReview> reviews = txService.listReviews(application.getId());
        vo.setReviews(reviews == null ? new ArrayList<>()
                : reviews.stream().map(this::toReviewVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleApplicationConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleApplication application = new VehicleApplication();
        application.setCompanyId(companyId);
        applyApplicationFields(application, request, true);
        application.setApplicationStatus(VehicleApplicationConstants.STATUS_DRAFT);
        application.setReviewLevel(0);
        application.setReviewResult(VehicleApplicationConstants.REVIEW_PENDING);
        application.setSubmittedAt(null);
        application.setVersion(0);
        application.setCreatedBy(operator.getOperatorId());
        application.setUpdatedBy(operator.getOperatorId());
        application.setApplicationNo(numberGenerator.next(VehicleApplicationConstants.NUMBER_APPLICATION, null));
        return String.valueOf(txService.create(application, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少用车申请ID");
        }
        String fingerprint = upsertFingerprint(VehicleApplicationConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleApplication current = requireApplication(companyId, request.getId());
        if (!VehicleApplicationConstants.STATUS_DRAFT.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅草稿状态的用车申请可修改，当前状态：" + current.getApplicationStatus());
        }
        VehicleApplication patch = new VehicleApplication();
        patch.setId(current.getId());
        applyApplicationFields(patch, request, false);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.updateDraft(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyApplicationFields(VehicleApplication target, VehicleApplicationUpsertRequest request,
                                        boolean create) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        if (create) {
            target.setApplicantId(ValueFormats.requireId(request.getApplicantId(), "申请人ID"));
            target.setApplicantName(ValueFormats.requireText(request.getApplicantName(), "申请人姓名", 128));
        }
        target.setDepartmentId(request.getDepartmentId());
        target.setDepartmentName(ValueFormats.trimToNull(request.getDepartmentName(), 128, "申请部门"));
        target.setContactMobile(ValueFormats.trimToNull(request.getContactMobile(), 64, "联系电话"));
        target.setApplicationType(normalizeApplicationType(request.getApplicationType()));
        target.setTravelPurpose(ValueFormats.requireText(request.getTravelPurpose(), "用车事由", 1000));
        target.setPassengerCount(normalizePassengerCount(request.getPassengerCount()));
        target.setDepartureLocationId(request.getDepartureLocationId());
        target.setDepartureAddress(ValueFormats.trimToNull(request.getDepartureAddress(), 500, "出发地点"));
        target.setDestinationLocationId(request.getDestinationLocationId());
        target.setDestinationAddress(ValueFormats.trimToNull(request.getDestinationAddress(), 500, "目的地"));
        LocalDateTime plannedDepartureAt = request.getPlannedDepartureAt();
        if (plannedDepartureAt == null) {
            throw new ServiceException("计划出发时间不能为空");
        }
        LocalDateTime plannedReturnAt = request.getPlannedReturnAt();
        if (plannedReturnAt != null && !plannedReturnAt.isAfter(plannedDepartureAt)) {
            throw new ServiceException("计划返回时间必须晚于计划出发时间");
        }
        target.setPlannedDepartureAt(plannedDepartureAt);
        target.setPlannedReturnAt(plannedReturnAt);
        target.setVehicleCategoryId(request.getVehicleCategoryId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 2000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用车申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleApplicationConstants.ACTION_SUBMIT,
                str(companyId), str(applicationId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleApplication current = requireApplication(companyId, applicationId);
        if (!VehicleApplicationConstants.STATUS_DRAFT.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅草稿状态的用车申请可提交，当前状态：" + current.getApplicationStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_SUBMITTED);
        patch.setSubmittedAt(now);
        patch.setReviewResult(VehicleApplicationConstants.REVIEW_PENDING);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.transition(companyId, applicationId, VehicleApplicationConstants.STATUS_DRAFT, patch,
                VehicleApplicationConstants.ACTION_SUBMIT, null, operator, key, fingerprint);
    }

    @Override
    public void review(Long companyIdRaw, Long id, VehicleApplicationReviewRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用车申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reviewResult = normalizeReviewResult(request.getReviewResult());
        String reviewComment = ValueFormats.trimToNull(request.getReviewComment(), 1000, "审核意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleApplicationConstants.ACTION_REVIEW,
                str(companyId), str(applicationId), reviewResult, str(reviewComment)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleApplication current = requireApplication(companyId, applicationId);
        if (!VehicleApplicationConstants.REVIEWABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("仅已提交或审核中的用车申请可审核，当前状态：" + current.getApplicationStatus());
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getApplicantId()) || operatorId.equals(current.getCreatedBy())) {
            throw new ServiceException("申请人不得审核自己的申请");
        }
        int nextLevel = (current.getReviewLevel() == null ? 0 : current.getReviewLevel()) + 1;
        Long existed = reviewMapper.selectCount(Wrappers.<VehicleApplicationReview>lambdaQuery()
                .eq(VehicleApplicationReview::getApplicationId, applicationId)
                .eq(VehicleApplicationReview::getReviewLevel, nextLevel));
        if (existed != null && existed > 0L) {
            throw new ServiceException("该审核级别的审核记录已存在，不能重复审核");
        }
        LocalDateTime now = LocalDateTime.now();
        String targetStatus = resolveReviewedStatus(reviewResult);
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(targetStatus);
        patch.setReviewLevel(nextLevel);
        patch.setReviewResult(reviewResult);
        patch.setReviewComment(reviewComment);
        patch.setReviewedBy(operatorId);
        patch.setReviewedAt(now);
        patch.setUpdatedBy(operatorId);
        VehicleApplicationReview review = new VehicleApplicationReview();
        review.setCompanyId(companyId);
        review.setApplicationId(applicationId);
        review.setReviewLevel(nextLevel);
        review.setReviewerId(operatorId);
        review.setReviewerName(operator.getOperatorName());
        review.setReviewResult(reviewResult);
        review.setReviewComment(reviewComment);
        review.setReviewedAt(now);
        review.setReviewSnapshot(buildReviewSnapshot(current));
        txService.review(companyId, current, patch, review, operator, key, fingerprint);
    }

    @Override
    public void withdraw(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用车申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleApplicationConstants.ACTION_WITHDRAW,
                str(companyId), str(applicationId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleApplication current = requireApplication(companyId, applicationId);
        Long operatorId = operator.getOperatorId();
        if (!operatorId.equals(current.getCreatedBy()) && !operatorId.equals(current.getApplicantId())) {
            throw new ServiceException("仅申请人本人可撤回用车申请");
        }
        if (!VehicleApplicationConstants.WITHDRAWABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("仅已提交或审核中的用车申请可撤回，当前状态：" + current.getApplicationStatus());
        }
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_WITHDRAWN);
        patch.setUpdatedBy(operatorId);
        txService.transition(companyId, applicationId, current.getApplicationStatus(), patch,
                VehicleApplicationConstants.ACTION_WITHDRAW, null, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, VehicleActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用车申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = actionReason(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleApplicationConstants.ACTION_CANCEL,
                str(companyId), str(applicationId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleApplication current = requireApplication(companyId, applicationId);
        if (!VehicleApplicationConstants.CANCELLABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("当前状态不可取消，当前状态：" + current.getApplicationStatus());
        }
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_CANCELLED);
        patch.setUpdatedBy(operator.getOperatorId());
        txService.transition(companyId, applicationId, current.getApplicationStatus(), patch,
                VehicleApplicationConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleApplication requireApplication(Long companyId, Long id) {
        Long applicationId = ValueFormats.requireId(id, "用车申请ID");
        VehicleApplication application = txService.selectInCompany(companyId, applicationId);
        if (application == null) {
            throw new ServiceException("用车申请不存在或无权访问");
        }
        return application;
    }

    private String upsertFingerprint(String action, Long companyId, Long id,
                                     VehicleApplicationUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getApplicantId()), trim(request.getApplicantName()),
                str(request.getDepartmentId()), trim(request.getDepartmentName()),
                trim(request.getContactMobile()), trim(request.getApplicationType()),
                trim(request.getTravelPurpose()), str(request.getPassengerCount()),
                str(request.getDepartureLocationId()), trim(request.getDepartureAddress()),
                str(request.getDestinationLocationId()), trim(request.getDestinationAddress()),
                str(request.getPlannedDepartureAt()), str(request.getPlannedReturnAt()),
                str(request.getVehicleCategoryId()), trim(request.getRemark())));
    }

    private String buildReviewSnapshot(VehicleApplication application) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("applicationNo", application.getApplicationNo());
        snapshot.put("applicantId", application.getApplicantId());
        snapshot.put("applicantName", application.getApplicantName());
        snapshot.put("applicationType", application.getApplicationType());
        snapshot.put("travelPurpose", application.getTravelPurpose());
        snapshot.put("passengerCount", application.getPassengerCount());
        snapshot.put("plannedDepartureAt", str(application.getPlannedDepartureAt()));
        snapshot.put("plannedReturnAt", str(application.getPlannedReturnAt()));
        snapshot.put("applicationStatus", application.getApplicationStatus());
        snapshot.put("reviewLevel", application.getReviewLevel());
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            return json == null || json.trim().isEmpty() ? "{}" : json;
        } catch (Exception ex) {
            log.warn("用车申请审核快照序列化失败，回落空快照: applicationId={}, applicationNo={}",
                    application.getId(), application.getApplicationNo(), ex);
            return "{}";
        }
    }

    private static String resolveReviewedStatus(String reviewResult) {
        if (VehicleApplicationConstants.REVIEW_APPROVED.equals(reviewResult)) {
            return VehicleApplicationConstants.STATUS_APPROVED;
        }
        if (VehicleApplicationConstants.REVIEW_REJECTED.equals(reviewResult)) {
            return VehicleApplicationConstants.STATUS_REJECTED;
        }
        return VehicleApplicationConstants.STATUS_DRAFT;
    }

    private static String normalizeApplicationType(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleApplicationConstants.TYPE_OFFICIAL;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleApplicationConstants.APPLICATION_TYPES.contains(normalized)) {
            throw new ServiceException("用车申请类型不正确，仅支持 OFFICIAL/LOGISTICS/PLANT/OTHER");
        }
        return normalized;
    }

    private static String normalizeReviewResult(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("审核结果不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleApplicationConstants.REVIEW_RESULTS.contains(normalized)) {
            throw new ServiceException("审核结果不正确，仅支持 APPROVED/REJECTED/RETURNED");
        }
        return normalized;
    }

    private static int normalizePassengerCount(Integer passengerCount) {
        int value = passengerCount == null ? 1 : passengerCount;
        if (value < 1) {
            throw new ServiceException("乘车人数必须大于等于 1");
        }
        return value;
    }

    private static String actionReason(VehicleActionRequest request) {
        if (request == null) {
            return null;
        }
        String reason = firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
        return ValueFormats.trimToNull(reason, 1000, "取消原因");
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private VehicleApplicationVO toVO(VehicleApplication application) {
        VehicleApplicationVO vo = new VehicleApplicationVO();
        fillVO(vo, application);
        return vo;
    }

    private void fillVO(VehicleApplicationVO vo, VehicleApplication application) {
        vo.setId(ValueFormats.id(application.getId()));
        vo.setCompanyId(ValueFormats.id(application.getCompanyId()));
        vo.setSiteId(ValueFormats.id(application.getSiteId()));
        vo.setApplicationNo(application.getApplicationNo());
        vo.setApplicantId(ValueFormats.id(application.getApplicantId()));
        vo.setApplicantName(application.getApplicantName());
        vo.setDepartmentId(ValueFormats.id(application.getDepartmentId()));
        vo.setDepartmentName(application.getDepartmentName());
        vo.setContactMobile(application.getContactMobile());
        vo.setApplicationType(application.getApplicationType());
        vo.setTravelPurpose(application.getTravelPurpose());
        vo.setPassengerCount(application.getPassengerCount());
        vo.setDepartureLocationId(ValueFormats.id(application.getDepartureLocationId()));
        vo.setDepartureAddress(application.getDepartureAddress());
        vo.setDestinationLocationId(ValueFormats.id(application.getDestinationLocationId()));
        vo.setDestinationAddress(application.getDestinationAddress());
        vo.setPlannedDepartureAt(ValueFormats.dateTime(application.getPlannedDepartureAt()));
        vo.setPlannedReturnAt(ValueFormats.dateTime(application.getPlannedReturnAt()));
        vo.setVehicleCategoryId(ValueFormats.id(application.getVehicleCategoryId()));
        vo.setAssignedVehicleId(ValueFormats.id(application.getAssignedVehicleId()));
        vo.setAssignedDriverId(ValueFormats.id(application.getAssignedDriverId()));
        vo.setApplicationStatus(application.getApplicationStatus());
        vo.setReviewLevel(application.getReviewLevel());
        vo.setReviewResult(application.getReviewResult());
        vo.setReviewComment(application.getReviewComment());
        vo.setReviewedBy(ValueFormats.id(application.getReviewedBy()));
        vo.setReviewedAt(ValueFormats.dateTime(application.getReviewedAt()));
        vo.setSubmittedAt(ValueFormats.dateTime(application.getSubmittedAt()));
        vo.setRemark(application.getRemark());
        vo.setVersion(application.getVersion());
        vo.setCreatedBy(ValueFormats.id(application.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(application.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(application.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(application.getUpdatedAt()));
    }

    private VehicleApplicationReviewVO toReviewVO(VehicleApplicationReview review) {
        VehicleApplicationReviewVO vo = new VehicleApplicationReviewVO();
        vo.setId(ValueFormats.id(review.getId()));
        vo.setCompanyId(ValueFormats.id(review.getCompanyId()));
        vo.setApplicationId(ValueFormats.id(review.getApplicationId()));
        vo.setReviewLevel(review.getReviewLevel());
        vo.setReviewerId(ValueFormats.id(review.getReviewerId()));
        vo.setReviewerName(review.getReviewerName());
        vo.setReviewResult(review.getReviewResult());
        vo.setReviewComment(review.getReviewComment());
        vo.setReviewedAt(ValueFormats.dateTime(review.getReviewedAt()));
        vo.setReviewSnapshot(review.getReviewSnapshot());
        vo.setCreatedAt(ValueFormats.dateTime(review.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
