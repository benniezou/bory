package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorAppointmentGuest;
import com.bory.gad.visitor.domain.VisitorAppointmentRequirement;
import com.bory.gad.visitor.domain.VisitorAppointmentReview;
import com.bory.gad.visitor.dto.VisitorAppointmentGuestInput;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentRequirementInput;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.mapper.VisitorAppointmentGuestMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentRequirementMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentReviewMapper;
import com.bory.gad.visitor.mapper.VisitorHostReferenceMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorAppointmentService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorAppointmentGuestVO;
import com.bory.gad.visitor.vo.VisitorAppointmentRequirementVO;
import com.bory.gad.visitor.vo.VisitorAppointmentReviewVO;
import com.bory.gad.visitor.vo.VisitorAppointmentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-05 来访预约 / 来访申请 / 来访审核服务实现（05.2 / 05.3 / 05.4）。
 *
 * <p>来访事实共用 gad_visitor_appointment 一张表，source_type 区分预约 / 申请 / 临时来访：
 * 草稿修改 → 提交 → 被访人确认（通过 / 驳回 / 退回）；人员明细只存 visitor_id 引用访客档案，
 * 展示字段由 gad_visitor 实时派生（手机号掩码）。
 */
@Service
public class VisitorAppointmentServiceImpl implements VisitorAppointmentService {

    /** 访客业务历史/状态日志的 business_type 口径 */
    private static final String AUDIT_BIZ = "VISITOR_APPOINTMENT";

    /** 创建幂等业务类型 */
    private static final String BIZ_CREATE = "VISITOR_APPOINTMENT_CREATE";

    private static final int PAGE_MAX_SIZE = 200;

    private static final List<String> APPOINTMENT_TYPES = Arrays.asList(
            VisitorAppointment.TYPE_NORMAL,
            VisitorAppointment.TYPE_MEETING,
            VisitorAppointment.TYPE_INTERVIEW,
            VisitorAppointment.TYPE_DELIVERY,
            VisitorAppointment.TYPE_SERVICE,
            VisitorAppointment.TYPE_OTHER);

    private final VisitorAppointmentMapper appointmentMapper;

    private final VisitorAppointmentGuestMapper guestMapper;

    private final VisitorAppointmentReviewMapper reviewMapper;

    private final VisitorAppointmentRequirementMapper requirementMapper;

    private final VisitorMapper visitorMapper;

    private final VisitorHostReferenceMapper hostReferenceMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator businessNumberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    private final VisitorIdentityCrypto identityCrypto;

    public VisitorAppointmentServiceImpl(VisitorAppointmentMapper appointmentMapper,
                                         VisitorAppointmentGuestMapper guestMapper,
                                         VisitorAppointmentReviewMapper reviewMapper,
                                         VisitorAppointmentRequirementMapper requirementMapper,
                                         VisitorMapper visitorMapper,
                                         VisitorHostReferenceMapper hostReferenceMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         BusinessNumberGenerator businessNumberGenerator,
                                         AuditTrail auditTrail,
                                         VisitorAuditSupport visitorAuditSupport,
                                         VisitorIdentityCrypto identityCrypto) {
        this.appointmentMapper = appointmentMapper;
        this.guestMapper = guestMapper;
        this.reviewMapper = reviewMapper;
        this.requirementMapper = requirementMapper;
        this.visitorMapper = visitorMapper;
        this.hostReferenceMapper = hostReferenceMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.businessNumberGenerator = businessNumberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
        this.identityCrypto = identityCrypto;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<VisitorAppointmentVO> pageAppointments(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        LambdaQueryWrapper<VisitorAppointment> wrapper = baseQuery(query)
                .eq(VisitorAppointment::getSourceType, VisitorAppointment.SOURCE_APPOINTMENT);
        applyStatus(wrapper, query.getStatus());
        return queryPage(query, wrapper);
    }

    @Override
    public IPage<VisitorAppointmentVO> pageApplications(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        LambdaQueryWrapper<VisitorAppointment> wrapper = baseQuery(query);
        String sourceType = trim(query.getSourceType());
        if (StringUtils.hasText(sourceType)
                && (VisitorAppointment.SOURCE_APPLICATION.equals(sourceType)
                || VisitorAppointment.SOURCE_WALK_IN.equals(sourceType))) {
            wrapper.eq(VisitorAppointment::getSourceType, sourceType);
        } else {
            wrapper.in(VisitorAppointment::getSourceType,
                    Arrays.asList(VisitorAppointment.SOURCE_APPLICATION, VisitorAppointment.SOURCE_WALK_IN));
        }
        applyStatus(wrapper, query.getStatus());
        return queryPage(query, wrapper);
    }

    @Override
    public IPage<VisitorAppointmentVO> pageReviews(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        LambdaQueryWrapper<VisitorAppointment> wrapper = baseQuery(query);
        String status = trim(query.getStatus());
        if (!StringUtils.hasText(status)) {
            wrapper.eq(VisitorAppointment::getStatus, VisitorAppointment.STATUS_SUBMITTED);
        } else if (!"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(VisitorAppointment::getStatus, status);
        }
        return queryPage(query, wrapper);
    }

    @Override
    public IPage<VisitorAppointmentVO> pageAll(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        LambdaQueryWrapper<VisitorAppointment> wrapper = baseQuery(query);
        String sourceType = trim(query.getSourceType());
        if (StringUtils.hasText(sourceType)
                && (VisitorAppointment.SOURCE_APPOINTMENT.equals(sourceType)
                || VisitorAppointment.SOURCE_APPLICATION.equals(sourceType)
                || VisitorAppointment.SOURCE_WALK_IN.equals(sourceType))) {
            wrapper.eq(VisitorAppointment::getSourceType, sourceType);
        }
        applyStatus(wrapper, query.getStatus());
        return queryPage(query, wrapper);
    }

    @Override
    public VisitorAppointmentVO detail(Long id) {
        VisitorAppointment current = require(id);
        List<VisitorAppointmentGuest> guestRows = guestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .eq(VisitorAppointmentGuest::getAppointmentId, id)
                        .orderByAsc(VisitorAppointmentGuest::getGuestSequence));
        Map<Long, Visitor> visitors = loadVisitors(guestRows.stream()
                .map(VisitorAppointmentGuest::getVisitorId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet()));
        VisitorAppointmentVO vo = toVO(current, guestRows, visitors);

        List<VisitorAppointmentGuestVO> guests = new ArrayList<>();
        for (VisitorAppointmentGuest row : guestRows) {
            guests.add(toGuestVO(row, visitors.get(row.getVisitorId())));
        }

        List<VisitorAppointmentRequirementVO> requirements = new ArrayList<>();
        List<VisitorAppointmentRequirement> requirementRows = requirementMapper.selectList(
                Wrappers.<VisitorAppointmentRequirement>lambdaQuery()
                        .eq(VisitorAppointmentRequirement::getAppointmentId, id)
                        .orderByAsc(VisitorAppointmentRequirement::getId));
        for (VisitorAppointmentRequirement row : requirementRows) {
            requirements.add(toRequirementVO(row));
        }

        List<VisitorAppointmentReviewVO> reviews = new ArrayList<>();
        List<VisitorAppointmentReview> reviewRows = reviewMapper.selectList(
                Wrappers.<VisitorAppointmentReview>lambdaQuery()
                        .eq(VisitorAppointmentReview::getAppointmentId, id)
                        .orderByDesc(VisitorAppointmentReview::getReviewedAt));
        for (VisitorAppointmentReview row : reviewRows) {
            reviews.add(toReviewVO(row));
        }

        vo.setGuests(guests);
        vo.setRequirements(requirements);
        vo.setReviews(reviews);
        return vo;
    }

    // ------------------------------------------------------------ 写侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorAppointmentUpsertRequest req, String sourceType, String idempotencyKey) {
        if (req == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String resolvedSource = resolveSource(sourceType, req.getSourceType());
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                resolvedSource,
                nullToEmpty(req.getVisitSubject()),
                guestFingerprint(req.getGuests()),
                nullToEmpty(ValueFormats.id(req.getHostEmployeeId())),
                nullToEmpty(ValueFormats.id(req.getHostDeptId())),
                nullToEmpty(req.getExpectedArrivalAt()),
                nullToEmpty(req.getExpectedLeaveAt())));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, operator, now);
        VisitorAppointment appointment = new VisitorAppointment();
        appointment.setAppointmentNo(businessNumberGenerator.next(VisitorAppointment.NUMBER_BUSINESS_TYPE, null));
        appointment.setSourceType(resolvedSource);
        appointment.setAppointmentType(data.appointmentType);
        appointment.setVisitSubject(data.visitSubject);
        appointment.setVisitPurpose(data.visitPurpose);
        appointment.setVisitReason(ValueFormats.trimToNull(req.getVisitReason(), 500, "来访事由"));
        appointment.setReceptionistId(req.getReceptionistId());
        appointment.setActualGuestCount(0);
        appointment.setIdentityVerified(0);
        appointment.setPassReturned(0);
        appointment.setBelongingsChecked(0);
        appointment.setVehicleChecked(0);
        appointment.setHostConfirmed(0);
        appointment.setHostEmployeeId(data.hostEmployeeId);
        appointment.setHostDeptId(data.hostDeptId);
        appointment.setReceptionDeptId(req.getReceptionDeptId());
        appointment.setExpectedArrivalAt(data.expectedArrivalAt);
        appointment.setExpectedLeaveAt(data.expectedLeaveAt);
        appointment.setVisitLocationId(req.getVisitLocationId());
        appointment.setEntryGateLocationId(req.getEntryGateLocationId());
        appointment.setMeetingId(req.getMeetingId());
        appointment.setStatus(VisitorAppointment.STATUS_DRAFT);
        appointment.setRemark(data.remark);
        appointment.setCreatedBy(operator.getOperatorId());
        appointment.setCreatedAt(now);
        appointment.setUpdatedBy(operator.getOperatorId());
        appointment.setUpdatedAt(now);
        appointment.setVersionNo(1);
        appointment.setDelFlag("0");
        appointmentMapper.insert(appointment);
        insertDetails(appointment.getId(), data);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, appointment.getId(), "CREATE",
                null, auditSnapshot(appointment), null, operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, appointment.getId(), operator.getOperatorId());
        return appointment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VisitorAppointmentUpsertRequest req) {
        if (req == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许修改");
        }
        requireVersion(req.getVersion(), current);
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, operator, now);
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null,
                buildEditableUpdate(id, req.getVersion(), data, req, operator, now));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        replaceDetails(id, data);
        applyEditableForSnapshot(current, req, data, operator, now, req.getVersion() + 1);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "UPDATE",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_DRAFT.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许提交");
        }
        requireVersion(version, current);
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_SUBMITTED)
                .set(VisitorAppointment::getSubmittedAt, now)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, "BUSINESS", fromStatus,
                VisitorAppointment.STATUS_SUBMITTED, "SUBMIT", operator, null);
        current.setStatus(VisitorAppointment.STATUS_SUBMITTED);
        current.setSubmittedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "SUBMIT",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_DRAFT.equals(fromStatus)
                && !VisitorAppointment.STATUS_SUBMITTED.equals(fromStatus)
                && !VisitorAppointment.STATUS_CONFIRMED.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许取消");
        }
        requireVersion(version, current);
        String cancelReason = ValueFormats.requireText(reason, "取消原因", 1000);
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_CANCELLED)
                .set(VisitorAppointment::getCancelReason, cancelReason)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, "BUSINESS", fromStatus,
                VisitorAppointment.STATUS_CANCELLED, "CANCEL", operator, cancelReason);
        current.setStatus(VisitorAppointment.STATUS_CANCELLED);
        current.setCancelReason(cancelReason);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "CANCEL",
                before, auditSnapshot(current), cancelReason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void change(Long id, VisitorAppointmentUpsertRequest req) {
        if (req == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        boolean wasConfirmed = VisitorAppointment.STATUS_CONFIRMED.equals(fromStatus);
        if (!wasConfirmed && !VisitorAppointment.STATUS_SUBMITTED.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许变更");
        }
        requireVersion(req.getVersion(), current);
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, operator, now);
        Map<String, Object> before = auditSnapshot(current);
        String targetStatus = wasConfirmed ? VisitorAppointment.STATUS_SUBMITTED : fromStatus;
        LambdaUpdateWrapper<VisitorAppointment> wrapper = buildEditableUpdate(
                id, req.getVersion(), data, req, operator, now);
        wrapper.set(VisitorAppointment::getStatus, targetStatus);
        if (wasConfirmed) {
            wrapper.set(VisitorAppointment::getConfirmedBy, null)
                    .set(VisitorAppointment::getConfirmedAt, null)
                    .set(VisitorAppointment::getConfirmResult, null)
                    .set(VisitorAppointment::getConfirmComment, null);
        }
        int rows = appointmentMapper.update(null, wrapper);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        replaceDetails(id, data);
        applyEditableForSnapshot(current, req, data, operator, now, req.getVersion() + 1);
        current.setStatus(targetStatus);
        if (wasConfirmed) {
            current.setConfirmedBy(null);
            current.setConfirmedAt(null);
            current.setConfirmResult(null);
            current.setConfirmComment(null);
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "CHANGE",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, Integer version, String decision, String comment) {
        OperatorContext operator = OperatorContext.current();
        String dec = trim(decision);
        if (!VisitorAppointment.RESULT_APPROVED.equals(dec)
                && !VisitorAppointment.RESULT_REJECTED.equals(dec)
                && !VisitorAppointment.RESULT_RETURNED.equals(dec)) {
            throw new ServiceException("确认结果不合法");
        }
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_SUBMITTED.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许确认");
        }
        requireVersion(version, current);
        String confirmComment;
        if (VisitorAppointment.RESULT_APPROVED.equals(dec)) {
            confirmComment = ValueFormats.trimToNull(comment, 1000, "确认意见");
        } else if (VisitorAppointment.RESULT_REJECTED.equals(dec)) {
            if (comment == null || comment.trim().isEmpty()) {
                throw new ServiceException("驳回必须填写意见");
            }
            confirmComment = ValueFormats.requireText(comment, "确认意见", 1000);
        } else {
            if (comment == null || comment.trim().isEmpty()) {
                throw new ServiceException("退回必须填写意见");
            }
            confirmComment = ValueFormats.requireText(comment, "确认意见", 1000);
        }
        String toStatus;
        if (VisitorAppointment.RESULT_APPROVED.equals(dec)) {
            toStatus = VisitorAppointment.STATUS_CONFIRMED;
        } else if (VisitorAppointment.RESULT_REJECTED.equals(dec)) {
            toStatus = VisitorAppointment.STATUS_REJECTED;
        } else {
            toStatus = VisitorAppointment.STATUS_DRAFT;
        }
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getStatus, toStatus)
                .set(VisitorAppointment::getConfirmedBy, operator.getOperatorId())
                .set(VisitorAppointment::getConfirmedAt, now)
                .set(VisitorAppointment::getConfirmResult, dec)
                .set(VisitorAppointment::getConfirmComment, confirmComment)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        VisitorAppointmentReview review = new VisitorAppointmentReview();
        review.setAppointmentId(id);
        review.setReviewResult(dec);
        review.setReviewerId(operator.getOperatorId());
        review.setReviewComment(confirmComment);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
        auditTrail.logStatus(AUDIT_BIZ, id, "BUSINESS", fromStatus, toStatus,
                "CONFIRM", operator, confirmComment);
        auditTrail.logReview(AUDIT_BIZ, id, current.getAppointmentNo(), dec,
                fromStatus, toStatus, operator, confirmComment, "CONFIRM");
        current.setStatus(toStatus);
        current.setConfirmedBy(operator.getOperatorId());
        current.setConfirmedAt(now);
        current.setConfirmResult(dec);
        current.setConfirmComment(confirmComment);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "CONFIRM",
                before, auditSnapshot(current), confirmComment, operator);
    }

    // ------------------------------------------------------------ 查询装配

    private LambdaQueryWrapper<VisitorAppointment> baseQuery(VisitorAppointmentQuery query) {
        LambdaQueryWrapper<VisitorAppointment> wrapper = Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(StringUtils.hasText(query.getAppointmentType()), VisitorAppointment::getAppointmentType,
                        trim(query.getAppointmentType()))
                .eq(query.getHostEmployeeId() != null, VisitorAppointment::getHostEmployeeId,
                        query.getHostEmployeeId())
                .eq(query.getHostDeptId() != null, VisitorAppointment::getHostDeptId,
                        query.getHostDeptId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            Set<Long> matchedAppointmentIds = findGuestAppointmentIds(keyword);
            wrapper.and(w -> {
                w.like(VisitorAppointment::getAppointmentNo, keyword)
                        .or().like(VisitorAppointment::getVisitSubject, keyword);
                if (!matchedAppointmentIds.isEmpty()) {
                    w.or().in(VisitorAppointment::getId, matchedAppointmentIds);
                }
            });
        }
        String dateFrom = trim(query.getDateFrom());
        if (StringUtils.hasText(dateFrom)) {
            wrapper.ge(VisitorAppointment::getExpectedArrivalAt,
                    VisitorDateTimes.parse(dateFrom, "开始日期"));
        }
        String dateTo = trim(query.getDateTo());
        if (StringUtils.hasText(dateTo)) {
            LocalDateTime parsed = VisitorDateTimes.parse(dateTo, "结束日期");
            if (dateTo.length() <= 10) {
                wrapper.lt(VisitorAppointment::getExpectedArrivalAt, parsed.plusDays(1));
            } else {
                wrapper.le(VisitorAppointment::getExpectedArrivalAt, parsed);
            }
        }
        return wrapper;
    }

    private void applyStatus(LambdaQueryWrapper<VisitorAppointment> wrapper, String statusValue) {
        String status = trim(statusValue);
        if (StringUtils.hasText(status) && !"ALL".equalsIgnoreCase(status)) {
            wrapper.eq(VisitorAppointment::getStatus, status);
        }
    }

    private Set<Long> findGuestAppointmentIds(String keyword) {
        LambdaQueryWrapper<Visitor> visitorQuery = Wrappers.<Visitor>lambdaQuery()
                .select(Visitor::getId)
                .and(w -> w.like(Visitor::getVisitorName, keyword)
                        .or().like(Visitor::getVisitorCode, keyword));
        String normalizedMobile = identityCrypto.normalizeMobile(keyword);
        if (StringUtils.hasText(normalizedMobile) && normalizedMobile.length() >= 4) {
            try {
                String mobileHash = identityCrypto.hashMobile(normalizedMobile);
                visitorQuery.or().eq(Visitor::getMobileHash, mobileHash);
            } catch (RuntimeException ignored) {
                // 密钥未配置时手机号摘要不可用，仅按姓名/编码检索
            }
        }
        List<Long> visitorIds = visitorMapper.selectList(visitorQuery).stream()
                .map(Visitor::getId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        if (visitorIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<VisitorAppointmentGuest> guestRows = guestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .select(VisitorAppointmentGuest::getAppointmentId)
                        .in(VisitorAppointmentGuest::getVisitorId, visitorIds));
        Set<Long> ids = new LinkedHashSet<>();
        for (VisitorAppointmentGuest row : guestRows) {
            if (row.getAppointmentId() != null) {
                ids.add(row.getAppointmentId());
            }
        }
        return ids;
    }

    private IPage<VisitorAppointmentVO> queryPage(VisitorAppointmentQuery query,
                                                  LambdaQueryWrapper<VisitorAppointment> wrapper) {
        long pageSize = query.getPageSize() <= 0 ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0 ? 1L : query.getPageNum();
        wrapper.orderByDesc(VisitorAppointment::getCreatedAt);
        IPage<VisitorAppointment> result = appointmentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<VisitorAppointment> rows = result.getRecords();
        List<Long> appointmentIds = rows.stream().map(VisitorAppointment::getId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toList());
        Map<Long, List<VisitorAppointmentGuest>> guestsByAppointment = loadGuestsByAppointment(appointmentIds);
        Set<Long> visitorIds = new HashSet<>();
        for (List<VisitorAppointmentGuest> guestList : guestsByAppointment.values()) {
            for (VisitorAppointmentGuest guest : guestList) {
                if (guest.getVisitorId() != null) {
                    visitorIds.add(guest.getVisitorId());
                }
            }
        }
        Map<Long, Visitor> visitors = loadVisitors(visitorIds);
        Page<VisitorAppointmentVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<VisitorAppointmentVO> records = new ArrayList<>();
        for (VisitorAppointment row : rows) {
            records.add(toVO(row, guestsByAppointment.getOrDefault(row.getId(), Collections.emptyList()), visitors));
        }
        out.setRecords(records);
        return out;
    }

    private Map<Long, List<VisitorAppointmentGuest>> loadGuestsByAppointment(Collection<Long> appointmentIds) {
        Map<Long, List<VisitorAppointmentGuest>> map = new HashMap<>();
        if (appointmentIds == null || appointmentIds.isEmpty()) {
            return map;
        }
        List<VisitorAppointmentGuest> guestRows = guestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .in(VisitorAppointmentGuest::getAppointmentId, appointmentIds)
                        .orderByAsc(VisitorAppointmentGuest::getGuestSequence));
        for (VisitorAppointmentGuest row : guestRows) {
            map.computeIfAbsent(row.getAppointmentId(), k -> new ArrayList<>()).add(row);
        }
        return map;
    }

    private Map<Long, Visitor> loadVisitors(Collection<Long> visitorIds) {
        Map<Long, Visitor> map = new HashMap<>();
        if (visitorIds == null || visitorIds.isEmpty()) {
            return map;
        }
        List<Visitor> list = visitorMapper.selectList(
                Wrappers.<Visitor>lambdaQuery().in(Visitor::getId, visitorIds));
        for (Visitor visitor : list) {
            map.put(visitor.getId(), visitor);
        }
        return map;
    }

    private VisitorAppointment require(Long id) {
        if (id == null) {
            throw new ServiceException("来访单ID不能为空");
        }
        VisitorAppointment current = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getId, id));
        if (current == null) {
            throw new ServiceException("来访单不存在或已删除");
        }
        return current;
    }

    private static void requireVersion(Integer version, VisitorAppointment current) {
        if (version == null || !version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
    }

    // ------------------------------------------------------------ 校验与装配

    private static String resolveSource(String sourceType, String requestSourceType) {
        if (sourceType == null || sourceType.trim().isEmpty()) {
            String requested = trim(requestSourceType);
            if (!StringUtils.hasText(requested) || VisitorAppointment.SOURCE_APPLICATION.equals(requested)) {
                return VisitorAppointment.SOURCE_APPLICATION;
            }
            if (VisitorAppointment.SOURCE_WALK_IN.equals(requested)) {
                return VisitorAppointment.SOURCE_WALK_IN;
            }
            if (VisitorAppointment.SOURCE_APPOINTMENT.equals(requested)) {
                return VisitorAppointment.SOURCE_APPOINTMENT;
            }
            throw new ServiceException("来源类型不合法");
        }
        String normalized = sourceType.trim();
        if (VisitorAppointment.SOURCE_APPOINTMENT.equals(normalized)
                || VisitorAppointment.SOURCE_APPLICATION.equals(normalized)
                || VisitorAppointment.SOURCE_WALK_IN.equals(normalized)) {
            return normalized;
        }
        throw new ServiceException("来源类型不合法");
    }

    private EditableFields validateAndBuild(VisitorAppointmentUpsertRequest req,
                                            OperatorContext operator, LocalDateTime now) {
        EditableFields data = new EditableFields();
        data.appointmentType = normalizeAppointmentType(req.getAppointmentType());
        data.visitSubject = ValueFormats.requireText(req.getVisitSubject(), "来访主题", 255);
        data.visitPurpose = ValueFormats.trimToNull(req.getVisitPurpose(), 1000, "来访目的");
        data.hostDeptId = ValueFormats.requireId(req.getHostDeptId(), "被访部门");
        data.hostEmployeeId = ValueFormats.requireId(req.getHostEmployeeId(), "被访员工");
        validateHost(data.hostDeptId, data.hostEmployeeId);
        data.expectedArrivalAt = VisitorDateTimes.require(req.getExpectedArrivalAt(), "预计到访时间");
        data.expectedLeaveAt = VisitorDateTimes.parse(req.getExpectedLeaveAt(), "预计离开时间");
        if (data.expectedLeaveAt != null && !data.expectedLeaveAt.isAfter(data.expectedArrivalAt)) {
            throw new ServiceException("预计离开时间必须晚于预计到访时间");
        }
        data.remark = ValueFormats.trimToNull(req.getRemark(), 500, "备注");
        data.guests = buildGuests(req.getGuests(), now);
        data.requirements = buildRequirements(req.getRequirements(), operator, now);
        return data;
    }

    private void validateHost(Long hostDeptId, Long hostEmployeeId) {
        if (hostReferenceMapper.countOrg(hostDeptId) == 0) {
            throw new ServiceException("被访部门不存在或已删除");
        }
        if (hostReferenceMapper.countEmployee(hostEmployeeId) == 0) {
            throw new ServiceException("被访人不存在或已删除");
        }
        if (hostReferenceMapper.countActiveAssignment(hostEmployeeId, hostDeptId) == 0) {
            throw new ServiceException("被访人不属于所选被访部门");
        }
    }

    private static String normalizeAppointmentType(String value) {
        if (value == null || value.trim().isEmpty()) {
            return VisitorAppointment.DEFAULT_APPOINTMENT_TYPE;
        }
        String trimmed = value.trim();
        if (!APPOINTMENT_TYPES.contains(trimmed)) {
            throw new ServiceException("来访类型不合法");
        }
        return trimmed;
    }

    private List<VisitorAppointmentGuest> buildGuests(List<VisitorAppointmentGuestInput> inputs, LocalDateTime now) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("来访人员至少填写1人");
        }
        Set<Long> visitorIds = new LinkedHashSet<>();
        for (VisitorAppointmentGuestInput input : inputs) {
            if (input == null) {
                throw new ServiceException("来访人员明细不能为空");
            }
            Long visitorId = ValueFormats.requireId(input.getVisitorId(), "来访人员");
            if (!visitorIds.add(visitorId)) {
                throw new ServiceException("同一来访单中来访人员不能重复");
            }
        }
        Map<Long, Visitor> visitors = loadVisitors(visitorIds);
        for (Long visitorId : visitorIds) {
            Visitor visitor = visitors.get(visitorId);
            if (visitor == null || !Visitor.STATUS_ACTIVE.equals(visitor.getVisitorStatus())) {
                throw new ServiceException("来访人员档案不存在或已停用");
            }
        }
        List<VisitorAppointmentGuest> list = new ArrayList<>();
        Set<Integer> usedSequences = new HashSet<>();
        int autoSequence = 0;
        int primaryIndex = -1;
        for (VisitorAppointmentGuestInput input : inputs) {
            autoSequence++;
            Integer sequence = input.getGuestSequence() == null ? Integer.valueOf(autoSequence) : input.getGuestSequence();
            if (sequence <= 0) {
                throw new ServiceException("来访人员序号必须大于 0");
            }
            if (!usedSequences.add(sequence)) {
                throw new ServiceException("来访人员序号重复");
            }
            if (Boolean.TRUE.equals(input.getIsPrimaryContact()) && primaryIndex < 0) {
                primaryIndex = list.size();
            }
            VisitorAppointmentGuest guest = new VisitorAppointmentGuest();
            guest.setVisitorId(input.getVisitorId());
            guest.setGuestSequence(sequence);
            guest.setIsPrimaryContact(0);
            guest.setRemark(ValueFormats.trimToNull(input.getRemark(), 500, "人员备注"));
            guest.setCheckStatus(VisitorAppointmentGuest.CHECK_STATUS_PENDING);
            guest.setCreatedAt(now);
            guest.setUpdatedAt(now);
            guest.setVersionNo(1);
            guest.setDelFlag("0");
            list.add(guest);
        }
        if (primaryIndex < 0) {
            primaryIndex = 0;
        }
        list.get(primaryIndex).setIsPrimaryContact(1);
        return list;
    }

    private List<VisitorAppointmentRequirement> buildRequirements(List<VisitorAppointmentRequirementInput> inputs, OperatorContext operator,
                                                                  LocalDateTime now) {
        List<VisitorAppointmentRequirement> list = new ArrayList<>();
        if (inputs == null || inputs.isEmpty()) {
            return list;
        }
        for (VisitorAppointmentRequirementInput input : inputs) {
            if (input == null) {
                throw new ServiceException("接待要求不能为空");
            }
            VisitorAppointmentRequirement requirement = new VisitorAppointmentRequirement();
            requirement.setRequirementType(ValueFormats.requireText(input.getRequirementType(), "需求类型", 32));
            requirement.setRequirementDesc(ValueFormats.requireText(input.getRequirementDesc(), "需求说明", 1000));
            requirement.setRequiredAt(VisitorDateTimes.parse(input.getRequiredAt(), "要求时间"));
            requirement.setLocationId(input.getLocationId());
            requirement.setStatus(VisitorAppointmentRequirement.STATUS_PENDING);
            requirement.setCreatedBy(operator.getOperatorId());
            requirement.setCreatedAt(now);
            requirement.setUpdatedBy(operator.getOperatorId());
            requirement.setUpdatedAt(now);
            requirement.setVersionNo(1);
            requirement.setDelFlag("0");
            list.add(requirement);
        }
        return list;
    }

    private void insertDetails(Long appointmentId, EditableFields data) {
        for (VisitorAppointmentGuest guest : data.guests) {
            guest.setAppointmentId(appointmentId);
            guestMapper.insert(guest);
        }
        for (VisitorAppointmentRequirement requirement : data.requirements) {
            requirement.setAppointmentId(appointmentId);
            requirementMapper.insert(requirement);
        }
    }

    /** 全量替换：访客明细物理删除（唯一键不含 del_flag），需求明细逻辑删除后重新插入。 */
    private void replaceDetails(Long appointmentId, EditableFields data) {
        guestMapper.deletePhysicallyByAppointment(appointmentId);
        requirementMapper.delete(Wrappers.<VisitorAppointmentRequirement>lambdaQuery()
                .eq(VisitorAppointmentRequirement::getAppointmentId, appointmentId));
        for (VisitorAppointmentGuest guest : data.guests) {
            guest.setAppointmentId(appointmentId);
            guestMapper.insert(guest);
        }
        for (VisitorAppointmentRequirement requirement : data.requirements) {
            requirement.setAppointmentId(appointmentId);
            requirementMapper.insert(requirement);
        }
    }

    /** 可编辑列显式 set（支持把可空字段置空），条件含 id + versionNo。 */
    private LambdaUpdateWrapper<VisitorAppointment> buildEditableUpdate(Long id, Integer version,
                                                                       EditableFields data,
                                                                       VisitorAppointmentUpsertRequest req,
                                                                       OperatorContext operator, LocalDateTime now) {
        return Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getAppointmentType, data.appointmentType)
                .set(VisitorAppointment::getVisitSubject, data.visitSubject)
                .set(VisitorAppointment::getVisitPurpose, data.visitPurpose)
                .set(VisitorAppointment::getVisitReason,
                        ValueFormats.trimToNull(req.getVisitReason(), 500, "来访事由"))
                .set(VisitorAppointment::getReceptionistId, req.getReceptionistId())
                .set(VisitorAppointment::getHostEmployeeId, data.hostEmployeeId)
                .set(VisitorAppointment::getHostDeptId, data.hostDeptId)
                .set(VisitorAppointment::getReceptionDeptId, req.getReceptionDeptId())
                .set(VisitorAppointment::getExpectedArrivalAt, data.expectedArrivalAt)
                .set(VisitorAppointment::getExpectedLeaveAt, data.expectedLeaveAt)
                .set(VisitorAppointment::getVisitLocationId, req.getVisitLocationId())
                .set(VisitorAppointment::getEntryGateLocationId, req.getEntryGateLocationId())
                .set(VisitorAppointment::getMeetingId, req.getMeetingId())
                .set(VisitorAppointment::getRemark, data.remark)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1);
    }

    private static void applyEditableForSnapshot(VisitorAppointment target, VisitorAppointmentUpsertRequest req,
                                                 EditableFields data, OperatorContext operator,
                                                 LocalDateTime now, Integer newVersion) {
        target.setAppointmentType(data.appointmentType);
        target.setVisitSubject(data.visitSubject);
        target.setVisitPurpose(data.visitPurpose);
        target.setVisitReason(ValueFormats.trimToNull(req.getVisitReason(), 500, "来访事由"));
        target.setReceptionistId(req.getReceptionistId());
        target.setHostEmployeeId(data.hostEmployeeId);
        target.setHostDeptId(data.hostDeptId);
        target.setReceptionDeptId(req.getReceptionDeptId());
        target.setExpectedArrivalAt(data.expectedArrivalAt);
        target.setExpectedLeaveAt(data.expectedLeaveAt);
        target.setVisitLocationId(req.getVisitLocationId());
        target.setEntryGateLocationId(req.getEntryGateLocationId());
        target.setMeetingId(req.getMeetingId());
        target.setRemark(data.remark);
        target.setUpdatedBy(operator.getOperatorId());
        target.setUpdatedAt(now);
        target.setVersionNo(newVersion);
    }

    // ------------------------------------------------------------ VO 与快照转换

    private VisitorAppointmentVO toVO(VisitorAppointment a, List<VisitorAppointmentGuest> guests,
                                      Map<Long, Visitor> visitors) {
        VisitorAppointmentVO vo = new VisitorAppointmentVO();
        vo.setId(ValueFormats.id(a.getId()));
        vo.setAppointmentNo(a.getAppointmentNo());
        vo.setSourceType(a.getSourceType());
        vo.setAppointmentType(a.getAppointmentType());
        vo.setVisitSubject(a.getVisitSubject());
        vo.setVisitPurpose(a.getVisitPurpose());
        VisitorAppointmentGuest primaryGuest = resolvePrimaryGuest(guests);
        Visitor primaryVisitor = primaryGuest == null ? null : visitors.get(primaryGuest.getVisitorId());
        if (primaryVisitor != null) {
            vo.setVisitorId(ValueFormats.id(primaryVisitor.getId()));
            vo.setVisitorName(primaryVisitor.getVisitorName());
            vo.setVisitorMobile(maskMobile(primaryVisitor));
            vo.setVisitorOrgName(primaryVisitor.getUnitName());
        }
        vo.setVisitorCount(guests == null ? 0 : guests.size());
        vo.setHostEmployeeId(ValueFormats.id(a.getHostEmployeeId()));
        vo.setHostDeptId(ValueFormats.id(a.getHostDeptId()));
        vo.setReceptionDeptId(ValueFormats.id(a.getReceptionDeptId()));
        vo.setExpectedArrivalAt(ValueFormats.dateTime(a.getExpectedArrivalAt()));
        vo.setExpectedLeaveAt(ValueFormats.dateTime(a.getExpectedLeaveAt()));
        vo.setVisitLocationId(ValueFormats.id(a.getVisitLocationId()));
        vo.setEntryGateLocationId(ValueFormats.id(a.getEntryGateLocationId()));
        vo.setMeetingId(ValueFormats.id(a.getMeetingId()));
        vo.setStatus(a.getStatus());
        vo.setSubmittedAt(ValueFormats.dateTime(a.getSubmittedAt()));
        vo.setConfirmedBy(ValueFormats.id(a.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(a.getConfirmedAt()));
        vo.setConfirmResult(a.getConfirmResult());
        vo.setConfirmComment(a.getConfirmComment());
        vo.setVisitReason(a.getVisitReason());
        vo.setReceptionistId(ValueFormats.id(a.getReceptionistId()));
        vo.setCancelReason(a.getCancelReason());
        vo.setActualGuestCount(a.getActualGuestCount());
        vo.setCheckinNo(a.getCheckinNo());
        vo.setCheckinAt(ValueFormats.dateTime(a.getCheckinAt()));
        vo.setCheckinMethod(a.getCheckinMethod());
        vo.setCheckinRemark(a.getCheckinRemark());
        vo.setIdentityVerified(toBool(a.getIdentityVerified()));
        vo.setVerifiedBy(ValueFormats.id(a.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(a.getVerifiedAt()));
        vo.setCheckoutNo(a.getCheckoutNo());
        vo.setCheckoutAt(ValueFormats.dateTime(a.getCheckoutAt()));
        vo.setCheckoutGateLocationId(ValueFormats.id(a.getCheckoutGateLocationId()));
        vo.setCheckoutMethod(a.getCheckoutMethod());
        vo.setPassReturned(toBool(a.getPassReturned()));
        vo.setBelongingsChecked(toBool(a.getBelongingsChecked()));
        vo.setVehicleChecked(toBool(a.getVehicleChecked()));
        vo.setHostConfirmed(toBool(a.getHostConfirmed()));
        vo.setCheckoutOperatorId(ValueFormats.id(a.getCheckoutOperatorId()));
        vo.setCheckoutResult(a.getCheckoutResult());
        vo.setExceptionNote(a.getExceptionNote());
        vo.setPassNo(a.getPassNo());
        vo.setPassType(a.getPassType());
        vo.setPassCardNo(a.getPassCardNo());
        vo.setPassIssuedAt(ValueFormats.dateTime(a.getPassIssuedAt()));
        vo.setPassValidFrom(ValueFormats.dateTime(a.getPassValidFrom()));
        vo.setPassValidTo(ValueFormats.dateTime(a.getPassValidTo()));
        vo.setPassStatus(a.getPassStatus());
        vo.setPassIssuedBy(ValueFormats.id(a.getPassIssuedBy()));
        vo.setPassReturnedAt(ValueFormats.dateTime(a.getPassReturnedAt()));
        vo.setPassReturnedBy(ValueFormats.id(a.getPassReturnedBy()));
        vo.setPassRevokedAt(ValueFormats.dateTime(a.getPassRevokedAt()));
        vo.setPassRevokedBy(ValueFormats.id(a.getPassRevokedBy()));
        vo.setPassRevokeReason(a.getPassRevokeReason());
        vo.setRemark(a.getRemark());
        vo.setCreatedBy(ValueFormats.id(a.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(a.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(a.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(a.getUpdatedAt()));
        vo.setVersion(a.getVersionNo());
        return vo;
    }

    private static VisitorAppointmentGuest resolvePrimaryGuest(List<VisitorAppointmentGuest> guests) {
        if (guests == null || guests.isEmpty()) {
            return null;
        }
        for (VisitorAppointmentGuest guest : guests) {
            if (guest.getIsPrimaryContact() != null && guest.getIsPrimaryContact() == 1) {
                return guest;
            }
        }
        return guests.get(0);
    }

    private String maskMobile(Visitor visitor) {
        if (visitor == null || !StringUtils.hasText(visitor.getMobileEnc())) {
            return null;
        }
        try {
            return identityCrypto.maskMobile(identityCrypto.decryptSecret(visitor.getMobileEnc()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private VisitorAppointmentGuestVO toGuestVO(VisitorAppointmentGuest g, Visitor v) {
        VisitorAppointmentGuestVO vo = new VisitorAppointmentGuestVO();
        vo.setId(ValueFormats.id(g.getId()));
        vo.setAppointmentId(ValueFormats.id(g.getAppointmentId()));
        vo.setVisitorId(ValueFormats.id(g.getVisitorId()));
        vo.setGuestSequence(g.getGuestSequence());
        vo.setIsPrimaryContact(g.getIsPrimaryContact() != null && g.getIsPrimaryContact() == 1);
        vo.setCheckStatus(g.getCheckStatus());
        vo.setRemark(g.getRemark());
        if (v != null) {
            String maskedMobile = maskMobile(v);
            vo.setGuestName(v.getVisitorName());
            vo.setMobile(maskedMobile);
            vo.setOrganizationName(v.getUnitName());
            vo.setVisitorCode(v.getVisitorCode());
            vo.setUnitName(v.getUnitName());
            vo.setVisitorCategory(v.getVisitorCategory());
            vo.setMobileMasked(maskedMobile);
            vo.setVisitorStatus(v.getVisitorStatus());
        }
        return vo;
    }

    private static VisitorAppointmentRequirementVO toRequirementVO(VisitorAppointmentRequirement r) {
        VisitorAppointmentRequirementVO vo = new VisitorAppointmentRequirementVO();
        vo.setId(ValueFormats.id(r.getId()));
        vo.setAppointmentId(ValueFormats.id(r.getAppointmentId()));
        vo.setRequirementType(r.getRequirementType());
        vo.setRequirementDesc(r.getRequirementDesc());
        vo.setRequiredAt(ValueFormats.dateTime(r.getRequiredAt()));
        vo.setLocationId(ValueFormats.id(r.getLocationId()));
        vo.setStatus(r.getStatus());
        vo.setAssignedTo(ValueFormats.id(r.getAssignedTo()));
        vo.setResultNote(r.getResultNote());
        return vo;
    }

    private static VisitorAppointmentReviewVO toReviewVO(VisitorAppointmentReview r) {
        VisitorAppointmentReviewVO vo = new VisitorAppointmentReviewVO();
        vo.setId(ValueFormats.id(r.getId()));
        vo.setAppointmentId(ValueFormats.id(r.getAppointmentId()));
        vo.setReviewResult(r.getReviewResult());
        vo.setReviewerId(ValueFormats.id(r.getReviewerId()));
        vo.setReviewComment(r.getReviewComment());
        vo.setReviewedAt(ValueFormats.dateTime(r.getReviewedAt()));
        return vo;
    }

    private static Map<String, Object> auditSnapshot(VisitorAppointment a) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(a.getId()));
        map.put("appointmentNo", a.getAppointmentNo());
        map.put("sourceType", a.getSourceType());
        map.put("appointmentType", a.getAppointmentType());
        map.put("visitSubject", a.getVisitSubject());
        map.put("visitPurpose", a.getVisitPurpose());
        map.put("hostEmployeeId", ValueFormats.id(a.getHostEmployeeId()));
        map.put("hostDeptId", ValueFormats.id(a.getHostDeptId()));
        map.put("receptionDeptId", ValueFormats.id(a.getReceptionDeptId()));
        map.put("expectedArrivalAt", ValueFormats.dateTime(a.getExpectedArrivalAt()));
        map.put("expectedLeaveAt", ValueFormats.dateTime(a.getExpectedLeaveAt()));
        map.put("visitLocationId", ValueFormats.id(a.getVisitLocationId()));
        map.put("entryGateLocationId", ValueFormats.id(a.getEntryGateLocationId()));
        map.put("meetingId", ValueFormats.id(a.getMeetingId()));
        map.put("status", a.getStatus());
        map.put("submittedAt", ValueFormats.dateTime(a.getSubmittedAt()));
        map.put("confirmedBy", ValueFormats.id(a.getConfirmedBy()));
        map.put("confirmedAt", ValueFormats.dateTime(a.getConfirmedAt()));
        map.put("confirmResult", a.getConfirmResult());
        map.put("confirmComment", a.getConfirmComment());
        map.put("cancelReason", a.getCancelReason());
        map.put("remark", a.getRemark());
        map.put("versionNo", a.getVersionNo());
        return map;
    }

    private static String guestFingerprint(List<VisitorAppointmentGuestInput> guests) {
        if (guests == null || guests.isEmpty()) {
            return "";
        }
        List<String> ids = new ArrayList<>();
        for (VisitorAppointmentGuestInput guest : guests) {
            if (guest != null && guest.getVisitorId() != null) {
                ids.add(String.valueOf(guest.getVisitorId()));
            }
        }
        Collections.sort(ids);
        return String.join(",", ids);
    }

    private static Boolean toBool(Integer value) {
        return value != null && value == 1;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 校验归一后的可编辑字段与明细。 */
    private static final class EditableFields {

        private String appointmentType;

        private String visitSubject;

        private String visitPurpose;

        private Long hostDeptId;

        private Long hostEmployeeId;

        private LocalDateTime expectedArrivalAt;

        private LocalDateTime expectedLeaveAt;

        private String remark;

        private List<VisitorAppointmentGuest> guests;

        private List<VisitorAppointmentRequirement> requirements;
    }
}
