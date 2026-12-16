package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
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
import com.bory.gad.visitor.service.VisitorAppointmentService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-05 来访预约 / 来访申请 / 来访审核服务实现（05.2 / 05.3 / 05.4）。
 *
 * <p>来访事实共用 gad_visitor_appointment 一张表，source_type 区分预约 / 申请 / 临时来访：
 * 草稿修改 → 提交 → 被访人确认（通过 / 驳回 / 退回）；确认记录追加写入 appointment_review；
 * 人员明细与接待要求随主表整组替换。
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

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator businessNumberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorAppointmentServiceImpl(VisitorAppointmentMapper appointmentMapper,
                                         VisitorAppointmentGuestMapper guestMapper,
                                         VisitorAppointmentReviewMapper reviewMapper,
                                         VisitorAppointmentRequirementMapper requirementMapper,
                                         CompanyScopeResolver companyScopeResolver,
                                         IdempotencyGuard idempotencyGuard,
                                         BusinessNumberGenerator businessNumberGenerator,
                                         AuditTrail auditTrail,
                                         VisitorAuditSupport visitorAuditSupport) {
        this.appointmentMapper = appointmentMapper;
        this.guestMapper = guestMapper;
        this.reviewMapper = reviewMapper;
        this.requirementMapper = requirementMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.businessNumberGenerator = businessNumberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<VisitorAppointmentVO> pageAppointments(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("缺少公司ID");
        }
        checkReadable(query.getCompanyId());
        LambdaQueryWrapper<VisitorAppointment> wrapper = baseQuery(query)
                .eq(VisitorAppointment::getSourceType, VisitorAppointment.SOURCE_APPOINTMENT);
        String status = trim(query.getStatus());
        if (StringUtils.hasText(status)) {
            wrapper.eq(VisitorAppointment::getStatus, status);
        }
        return queryPage(query, wrapper);
    }

    @Override
    public IPage<VisitorAppointmentVO> pageApplications(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("缺少公司ID");
        }
        checkReadable(query.getCompanyId());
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
        String status = trim(query.getStatus());
        if (StringUtils.hasText(status)) {
            wrapper.eq(VisitorAppointment::getStatus, status);
        }
        return queryPage(query, wrapper);
    }

    @Override
    public IPage<VisitorAppointmentVO> pageReviews(VisitorAppointmentQuery query) {
        if (query == null) {
            throw new ServiceException("缺少公司ID");
        }
        checkReadable(query.getCompanyId());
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
    public VisitorAppointmentVO detail(Long companyId, Long id) {
        checkReadable(companyId);
        VisitorAppointment current = require(companyId, id);
        VisitorAppointmentVO vo = toVO(current);

        List<VisitorAppointmentGuestVO> guests = new ArrayList<>();
        List<VisitorAppointmentGuest> guestRows = guestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .eq(VisitorAppointmentGuest::getCompanyId, companyId)
                        .eq(VisitorAppointmentGuest::getAppointmentId, id)
                        .orderByAsc(VisitorAppointmentGuest::getGuestSequence));
        for (VisitorAppointmentGuest row : guestRows) {
            guests.add(toGuestVO(row));
        }

        List<VisitorAppointmentRequirementVO> requirements = new ArrayList<>();
        List<VisitorAppointmentRequirement> requirementRows = requirementMapper.selectList(
                Wrappers.<VisitorAppointmentRequirement>lambdaQuery()
                        .eq(VisitorAppointmentRequirement::getCompanyId, companyId)
                        .eq(VisitorAppointmentRequirement::getAppointmentId, id)
                        .orderByAsc(VisitorAppointmentRequirement::getId));
        for (VisitorAppointmentRequirement row : requirementRows) {
            requirements.add(toRequirementVO(row));
        }

        List<VisitorAppointmentReviewVO> reviews = new ArrayList<>();
        List<VisitorAppointmentReview> reviewRows = reviewMapper.selectList(
                Wrappers.<VisitorAppointmentReview>lambdaQuery()
                        .eq(VisitorAppointmentReview::getCompanyId, companyId)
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
        Long companyId = req.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String resolvedSource = resolveSource(sourceType, req.getSourceType());
        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                nullToEmpty(ValueFormats.id(companyId)),
                resolvedSource,
                nullToEmpty(req.getVisitSubject()),
                nullToEmpty(req.getVisitorName()),
                nullToEmpty(ValueFormats.id(req.getHostEmployeeId())),
                nullToEmpty(req.getExpectedArrivalAt()),
                nullToEmpty(req.getExpectedLeaveAt())));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, companyId, operator, now);
        VisitorAppointment appointment = new VisitorAppointment();
        appointment.setCompanyId(companyId);
        appointment.setAppointmentNo(businessNumberGenerator.next(VisitorAppointment.NUMBER_BUSINESS_TYPE, null));
        appointment.setSourceType(resolvedSource);
        appointment.setAppointmentType(data.appointmentType);
        appointment.setVisitSubject(data.visitSubject);
        appointment.setVisitPurpose(data.visitPurpose);
        appointment.setVisitorName(data.visitorName);
        appointment.setVisitorMobile(data.visitorMobile);
        appointment.setVisitorOrgName(data.visitorOrgName);
        appointment.setVisitorCount(data.visitorCount);
        appointment.setHostEmployeeId(data.hostEmployeeId);
        appointment.setHostDeptId(req.getHostDeptId());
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
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, appointment.getId(), "CREATE",
                null, auditSnapshot(appointment), null, operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, appointment.getId(),
                companyId, operator.getOperatorId());
        return appointment.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VisitorAppointmentUpsertRequest req) {
        if (req == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = req.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorAppointment current = require(companyId, id);
        if (!VisitorAppointment.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许修改");
        }
        requireVersion(req.getVersion(), current);
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, companyId, operator, now);
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null,
                buildEditableUpdate(companyId, id, req.getVersion(), data, req, operator, now));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        replaceDetails(id, companyId, data);
        applyEditableForSnapshot(current, req, data, operator, now, req.getVersion() + 1);
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, id, "UPDATE",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorAppointment current = require(companyId, id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_DRAFT.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许提交");
        }
        requireVersion(version, current);
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> before = auditSnapshot(current);
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getCompanyId, companyId)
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
        auditTrail.logStatus(companyId, AUDIT_BIZ, id, "BUSINESS", fromStatus,
                VisitorAppointment.STATUS_SUBMITTED, "SUBMIT", operator, null);
        current.setStatus(VisitorAppointment.STATUS_SUBMITTED);
        current.setSubmittedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, id, "SUBMIT",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorAppointment current = require(companyId, id);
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
                .eq(VisitorAppointment::getCompanyId, companyId)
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
        auditTrail.logStatus(companyId, AUDIT_BIZ, id, "BUSINESS", fromStatus,
                VisitorAppointment.STATUS_CANCELLED, "CANCEL", operator, cancelReason);
        current.setStatus(VisitorAppointment.STATUS_CANCELLED);
        current.setCancelReason(cancelReason);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, id, "CANCEL",
                before, auditSnapshot(current), cancelReason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void change(Long id, VisitorAppointmentUpsertRequest req) {
        if (req == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = req.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorAppointment current = require(companyId, id);
        String fromStatus = current.getStatus();
        boolean wasConfirmed = VisitorAppointment.STATUS_CONFIRMED.equals(fromStatus);
        if (!wasConfirmed && !VisitorAppointment.STATUS_SUBMITTED.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许变更");
        }
        requireVersion(req.getVersion(), current);
        LocalDateTime now = LocalDateTime.now();
        EditableFields data = validateAndBuild(req, companyId, operator, now);
        Map<String, Object> before = auditSnapshot(current);
        String targetStatus = wasConfirmed ? VisitorAppointment.STATUS_SUBMITTED : fromStatus;
        LambdaUpdateWrapper<VisitorAppointment> wrapper = buildEditableUpdate(
                companyId, id, req.getVersion(), data, req, operator, now);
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
        replaceDetails(id, companyId, data);
        applyEditableForSnapshot(current, req, data, operator, now, req.getVersion() + 1);
        current.setStatus(targetStatus);
        if (wasConfirmed) {
            current.setConfirmedBy(null);
            current.setConfirmedAt(null);
            current.setConfirmResult(null);
            current.setConfirmComment(null);
        }
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, id, "CHANGE",
                before, auditSnapshot(current), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long id, Integer version, String decision, String comment) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String dec = trim(decision);
        if (!VisitorAppointment.RESULT_APPROVED.equals(dec)
                && !VisitorAppointment.RESULT_REJECTED.equals(dec)
                && !VisitorAppointment.RESULT_RETURNED.equals(dec)) {
            throw new ServiceException("确认结果不合法");
        }
        VisitorAppointment current = require(companyId, id);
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
                .eq(VisitorAppointment::getCompanyId, companyId)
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
        review.setCompanyId(companyId);
        review.setAppointmentId(id);
        review.setReviewResult(dec);
        review.setReviewerId(operator.getOperatorId());
        review.setReviewComment(confirmComment);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
        auditTrail.logStatus(companyId, AUDIT_BIZ, id, "BUSINESS", fromStatus, toStatus,
                "CONFIRM", operator, confirmComment);
        auditTrail.logReview(companyId, AUDIT_BIZ, id, current.getAppointmentNo(), dec,
                fromStatus, toStatus, operator, confirmComment, "CONFIRM");
        current.setStatus(toStatus);
        current.setConfirmedBy(operator.getOperatorId());
        current.setConfirmedAt(now);
        current.setConfirmResult(dec);
        current.setConfirmComment(confirmComment);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        current.setVersionNo(version + 1);
        visitorAuditSupport.logBusiness(companyId, AUDIT_BIZ, id, "CONFIRM",
                before, auditSnapshot(current), confirmComment, operator);
    }

    // ------------------------------------------------------------ 查询装配

    private void checkReadable(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
    }

    private LambdaQueryWrapper<VisitorAppointment> baseQuery(VisitorAppointmentQuery query) {
        LambdaQueryWrapper<VisitorAppointment> wrapper = Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getCompanyId, query.getCompanyId())
                .eq(StringUtils.hasText(query.getAppointmentType()), VisitorAppointment::getAppointmentType,
                        trim(query.getAppointmentType()))
                .eq(query.getHostEmployeeId() != null, VisitorAppointment::getHostEmployeeId,
                        query.getHostEmployeeId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorAppointment::getAppointmentNo, keyword)
                    .or().like(VisitorAppointment::getVisitorName, keyword)
                    .or().like(VisitorAppointment::getVisitSubject, keyword));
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

    private IPage<VisitorAppointmentVO> queryPage(VisitorAppointmentQuery query,
                                                  LambdaQueryWrapper<VisitorAppointment> wrapper) {
        long pageSize = query.getPageSize() <= 0 ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0 ? 1L : query.getPageNum();
        wrapper.orderByDesc(VisitorAppointment::getCreatedAt);
        IPage<VisitorAppointment> result = appointmentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VisitorAppointmentVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<VisitorAppointmentVO> records = new ArrayList<>();
        for (VisitorAppointment row : result.getRecords()) {
            records.add(toVO(row));
        }
        out.setRecords(records);
        return out;
    }

    private VisitorAppointment require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或来访单ID");
        }
        VisitorAppointment current = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getCompanyId, companyId)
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

    private EditableFields validateAndBuild(VisitorAppointmentUpsertRequest req, Long companyId,
                                            OperatorContext operator, LocalDateTime now) {
        EditableFields data = new EditableFields();
        data.appointmentType = normalizeAppointmentType(req.getAppointmentType());
        data.visitSubject = ValueFormats.requireText(req.getVisitSubject(), "来访主题", 255);
        data.visitPurpose = ValueFormats.trimToNull(req.getVisitPurpose(), 1000, "来访目的");
        data.visitorName = ValueFormats.requireText(req.getVisitorName(), "访客姓名", 128);
        data.visitorMobile = ValueFormats.trimToNull(req.getVisitorMobile(), 64, "访客联系电话");
        data.visitorOrgName = ValueFormats.trimToNull(req.getVisitorOrgName(), 255, "访客单位");
        data.visitorCount = normalizeVisitorCount(req.getVisitorCount());
        data.hostEmployeeId = ValueFormats.requireId(req.getHostEmployeeId(), "被访员工");
        data.expectedArrivalAt = VisitorDateTimes.require(req.getExpectedArrivalAt(), "预计到访时间");
        data.expectedLeaveAt = VisitorDateTimes.parse(req.getExpectedLeaveAt(), "预计离开时间");
        if (data.expectedLeaveAt != null && !data.expectedLeaveAt.isAfter(data.expectedArrivalAt)) {
            throw new ServiceException("预计离开时间必须晚于预计到访时间");
        }
        data.remark = ValueFormats.trimToNull(req.getRemark(), 500, "备注");
        data.guests = buildGuests(req.getGuests(), companyId, now);
        data.requirements = buildRequirements(req.getRequirements(), companyId, operator, now);
        return data;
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

    private static int normalizeVisitorCount(Integer value) {
        if (value == null) {
            return 1;
        }
        if (value < 1) {
            throw new ServiceException("来访人数必须大于 0");
        }
        return value;
    }

    private List<VisitorAppointmentGuest> buildGuests(List<VisitorAppointmentGuestInput> inputs,
                                                      Long companyId, LocalDateTime now) {
        List<VisitorAppointmentGuest> list = new ArrayList<>();
        if (inputs == null || inputs.isEmpty()) {
            return list;
        }
        Set<Integer> usedSequences = new HashSet<>();
        int autoSequence = 0;
        for (VisitorAppointmentGuestInput input : inputs) {
            autoSequence++;
            if (input == null) {
                throw new ServiceException("访客明细不能为空");
            }
            String guestName = ValueFormats.requireText(input.getGuestName(), "访客姓名", 128);
            String mobile = ValueFormats.trimToNull(input.getMobile(), 64, "访客联系电话");
            String organizationName = ValueFormats.trimToNull(input.getOrganizationName(), 255, "访客单位");
            Integer sequence = input.getGuestSequence() == null ? Integer.valueOf(autoSequence) : input.getGuestSequence();
            if (sequence <= 0) {
                throw new ServiceException("访客序号必须大于 0");
            }
            if (!usedSequences.add(sequence)) {
                throw new ServiceException("访客序号重复");
            }
            VisitorAppointmentGuest guest = new VisitorAppointmentGuest();
            guest.setCompanyId(companyId);
            guest.setGuestSequence(sequence);
            guest.setGuestName(guestName);
            guest.setMobile(mobile);
            guest.setOrganizationName(organizationName);
            guest.setIsPrimaryContact(Boolean.TRUE.equals(input.getIsPrimaryContact()) ? 1 : 0);
            guest.setCheckStatus(VisitorAppointmentGuest.CHECK_STATUS_PENDING);
            guest.setCreatedAt(now);
            guest.setUpdatedAt(now);
            guest.setVersionNo(1);
            guest.setDelFlag("0");
            list.add(guest);
        }
        return list;
    }

    private List<VisitorAppointmentRequirement> buildRequirements(List<VisitorAppointmentRequirementInput> inputs,
                                                                  Long companyId, OperatorContext operator,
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
            requirement.setCompanyId(companyId);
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
    private void replaceDetails(Long appointmentId, Long companyId, EditableFields data) {
        guestMapper.deletePhysicallyByAppointment(companyId, appointmentId);
        requirementMapper.delete(Wrappers.<VisitorAppointmentRequirement>lambdaQuery()
                .eq(VisitorAppointmentRequirement::getCompanyId, companyId)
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

    /** 可编辑列显式 set（支持把可空字段置空），条件含 companyId + id + versionNo。 */
    private LambdaUpdateWrapper<VisitorAppointment> buildEditableUpdate(Long companyId, Long id, Integer version,
                                                                       EditableFields data,
                                                                       VisitorAppointmentUpsertRequest req,
                                                                       OperatorContext operator, LocalDateTime now) {
        return Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getCompanyId, companyId)
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getAppointmentType, data.appointmentType)
                .set(VisitorAppointment::getVisitSubject, data.visitSubject)
                .set(VisitorAppointment::getVisitPurpose, data.visitPurpose)
                .set(VisitorAppointment::getVisitorName, data.visitorName)
                .set(VisitorAppointment::getVisitorMobile, data.visitorMobile)
                .set(VisitorAppointment::getVisitorOrgName, data.visitorOrgName)
                .set(VisitorAppointment::getVisitorCount, data.visitorCount)
                .set(VisitorAppointment::getHostEmployeeId, data.hostEmployeeId)
                .set(VisitorAppointment::getHostDeptId, req.getHostDeptId())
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
        target.setVisitorName(data.visitorName);
        target.setVisitorMobile(data.visitorMobile);
        target.setVisitorOrgName(data.visitorOrgName);
        target.setVisitorCount(data.visitorCount);
        target.setHostEmployeeId(data.hostEmployeeId);
        target.setHostDeptId(req.getHostDeptId());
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

    private static VisitorAppointmentVO toVO(VisitorAppointment a) {
        VisitorAppointmentVO vo = new VisitorAppointmentVO();
        vo.setId(ValueFormats.id(a.getId()));
        vo.setCompanyId(ValueFormats.id(a.getCompanyId()));
        vo.setAppointmentNo(a.getAppointmentNo());
        vo.setSourceType(a.getSourceType());
        vo.setAppointmentType(a.getAppointmentType());
        vo.setVisitSubject(a.getVisitSubject());
        vo.setVisitPurpose(a.getVisitPurpose());
        vo.setVisitorId(ValueFormats.id(a.getVisitorId()));
        vo.setVisitorName(a.getVisitorName());
        vo.setVisitorMobile(a.getVisitorMobile());
        vo.setVisitorOrgName(a.getVisitorOrgName());
        vo.setVisitorCount(a.getVisitorCount());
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
        vo.setCancelReason(a.getCancelReason());
        vo.setRemark(a.getRemark());
        vo.setCreatedBy(ValueFormats.id(a.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(a.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(a.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(a.getUpdatedAt()));
        vo.setVersion(a.getVersionNo());
        return vo;
    }

    private static VisitorAppointmentGuestVO toGuestVO(VisitorAppointmentGuest g) {
        VisitorAppointmentGuestVO vo = new VisitorAppointmentGuestVO();
        vo.setId(ValueFormats.id(g.getId()));
        vo.setAppointmentId(ValueFormats.id(g.getAppointmentId()));
        vo.setVisitorId(ValueFormats.id(g.getVisitorId()));
        vo.setGuestSequence(g.getGuestSequence());
        vo.setGuestName(g.getGuestName());
        vo.setMobile(g.getMobile());
        vo.setOrganizationName(g.getOrganizationName());
        vo.setIdentityType(g.getIdentityType());
        vo.setIsPrimaryContact(g.getIsPrimaryContact() != null && g.getIsPrimaryContact() == 1);
        vo.setCheckStatus(g.getCheckStatus());
        vo.setRemark(g.getRemark());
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
        map.put("companyId", ValueFormats.id(a.getCompanyId()));
        map.put("appointmentNo", a.getAppointmentNo());
        map.put("sourceType", a.getSourceType());
        map.put("appointmentType", a.getAppointmentType());
        map.put("visitSubject", a.getVisitSubject());
        map.put("visitPurpose", a.getVisitPurpose());
        map.put("visitorId", ValueFormats.id(a.getVisitorId()));
        map.put("visitorName", a.getVisitorName());
        map.put("visitorMobile", a.getVisitorMobile());
        map.put("visitorOrgName", a.getVisitorOrgName());
        map.put("visitorCount", a.getVisitorCount());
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

        private String visitorName;

        private String visitorMobile;

        private String visitorOrgName;

        private int visitorCount;

        private Long hostEmployeeId;

        private LocalDateTime expectedArrivalAt;

        private LocalDateTime expectedLeaveAt;

        private String remark;

        private List<VisitorAppointmentGuest> guests;

        private List<VisitorAppointmentRequirement> requirements;
    }
}
