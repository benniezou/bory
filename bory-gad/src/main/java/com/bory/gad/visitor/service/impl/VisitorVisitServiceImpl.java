package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorAppointmentGuest;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorCheckout;
import com.bory.gad.visitor.domain.VisitorPass;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingQuery;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleQuery;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckinRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckoutRequest;
import com.bory.gad.visitor.dto.VisitorVisitDecisionRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorVisitReasonRequest;
import com.bory.gad.visitor.mapper.VisitorAppointmentGuestMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.service.VisitorAppointmentService;
import com.bory.gad.visitor.service.VisitorBelongingService;
import com.bory.gad.visitor.service.VisitorVehicleService;
import com.bory.gad.visitor.service.VisitorVisitService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.BelongingVO;
import com.bory.gad.visitor.vo.VehicleVO;
import com.bory.gad.visitor.vo.VisitorAppointmentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 统一来访管理服务实现：主表 gad_visitor_appointment 承载全生命周期，物品/车辆为子表。 */
@Service
public class VisitorVisitServiceImpl implements VisitorVisitService {

    private static final String AUDIT_BIZ = "VISITOR_APPOINTMENT";

    private static final Set<String> CHECKIN_METHODS = new HashSet<>(Arrays.asList(
            VisitorCheckin.METHOD_MANUAL, VisitorCheckin.METHOD_QR, VisitorCheckin.METHOD_CARD,
            VisitorCheckin.METHOD_DEVICE, VisitorCheckin.METHOD_OTHER));

    private static final Set<String> CHECKOUT_METHODS = new HashSet<>(Arrays.asList(
            VisitorCheckout.METHOD_MANUAL, VisitorCheckout.METHOD_CARD, VisitorCheckout.METHOD_DEVICE,
            VisitorCheckout.METHOD_QR, VisitorCheckout.METHOD_OTHER));

    private static final Set<String> CHECKOUT_RESULTS = new HashSet<>(Arrays.asList(
            VisitorCheckout.RESULT_NORMAL, VisitorCheckout.RESULT_EXCEPTION,
            VisitorCheckout.RESULT_REQUIRES_REVIEW));

    private static final Set<String> PASS_TYPES = new HashSet<>(Arrays.asList(
            VisitorPass.TYPE_TEMPORARY, VisitorPass.TYPE_VIP, VisitorPass.TYPE_VEHICLE,
            VisitorPass.TYPE_CONTRACTOR, VisitorPass.TYPE_OTHER));

    private final VisitorAppointmentMapper appointmentMapper;

    private final VisitorAppointmentGuestMapper guestMapper;

    private final VisitorAppointmentService appointmentService;

    private final VisitorBelongingService belongingService;

    private final VisitorVehicleService vehicleService;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorVisitServiceImpl(VisitorAppointmentMapper appointmentMapper,
                                   VisitorAppointmentGuestMapper guestMapper,
                                   VisitorAppointmentService appointmentService,
                                   VisitorBelongingService belongingService,
                                   VisitorVehicleService vehicleService,
                                   BusinessNumberGenerator numberGenerator,
                                   AuditTrail auditTrail,
                                   VisitorAuditSupport visitorAuditSupport) {
        this.appointmentMapper = appointmentMapper;
        this.guestMapper = guestMapper;
        this.appointmentService = appointmentService;
        this.belongingService = belongingService;
        this.vehicleService = vehicleService;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读侧

    @Override
    public IPage<VisitorAppointmentVO> page(VisitorAppointmentQuery query) {
        return appointmentService.pageAll(query);
    }

    @Override
    public VisitorAppointmentVO detail(Long id) {
        VisitorAppointmentVO vo = appointmentService.detail(id);
        vo.setBelongings(listBelongings(id));
        vo.setVehicles(listVehicles(id));
        return vo;
    }

    // ------------------------------------------------------------ 预约/申请/审核委托

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorAppointmentUpsertRequest request, String idempotencyKey) {
        return appointmentService.create(request, null, idempotencyKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VisitorAppointmentUpsertRequest request) {
        appointmentService.update(id, request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id, Integer version) {
        appointmentService.submit(id, version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason) {
        appointmentService.cancel(id, version, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void change(Long id, VisitorAppointmentUpsertRequest request) {
        appointmentService.change(id, request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, VisitorVisitDecisionRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        appointmentService.confirm(id, request.getVersion(), request.getDecision(), request.getComment());
    }

    // ------------------------------------------------------------ 入访 / 在厂 / 异常

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkin(Long id, VisitorVisitCheckinRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.STATUS_CONFIRMED.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许入访登记");
        }
        requireVersion(request.getVersion(), current);
        String method = normalizeChoice(request.getCheckinMethod(), CHECKIN_METHODS,
                VisitorCheckin.METHOD_MANUAL, "入访方式不合法");
        if (request.getActualGuestCount() != null && request.getActualGuestCount() <= 0) {
            throw new ServiceException("实际到访人数必须大于 0");
        }
        int actualCount = resolveActualGuestCount(id, request.getActualGuestCount(), current.getActualGuestCount());
        String visitReason = ValueFormats.trimToNull(request.getVisitReason(), 500, "来访事由");
        if (visitReason == null) {
            visitReason = current.getVisitReason();
        }
        String checkinRemark = ValueFormats.trimToNull(request.getRemark(), 500, "入访备注");
        Long receptionistId = request.getReceptionistId() != null
                ? request.getReceptionistId() : current.getReceptionistId();
        boolean identityVerified = Boolean.TRUE.equals(request.getIdentityVerified());
        LocalDateTime now = LocalDateTime.now();
        String checkinNo = numberGenerator.next(VisitorCheckin.NUMBER_BUSINESS_TYPE, null);
        String fromStatus = current.getStatus();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_CHECKED_IN)
                .set(VisitorAppointment::getCheckinNo, checkinNo)
                .set(VisitorAppointment::getCheckinAt, now)
                .set(VisitorAppointment::getCheckinMethod, method)
                .set(VisitorAppointment::getCheckinRemark, checkinRemark)
                .set(VisitorAppointment::getIdentityVerified, identityVerified ? 1 : 0)
                .set(VisitorAppointment::getVerifiedBy, identityVerified ? operator.getOperatorId() : null)
                .set(VisitorAppointment::getVerifiedAt, identityVerified ? now : null)
                .set(VisitorAppointment::getActualGuestCount, actualCount)
                .set(VisitorAppointment::getVisitReason, visitReason)
                .set(VisitorAppointment::getReceptionistId, receptionistId)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                VisitorAppointment.STATUS_CHECKED_IN, "CHECKIN", operator, checkinRemark);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "CHECKIN",
                snapshot(current), snapshot(require(id)), checkinRemark, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enter(Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_CHECKED_IN.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许进入在厂状态");
        }
        requireVersion(version, current);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_IN_SITE)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                VisitorAppointment.STATUS_IN_SITE, "ENTER", operator, null);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "ENTER",
                snapshot(current), snapshot(require(id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, VisitorVisitReasonRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_CONFIRMED.equals(fromStatus)
                && !VisitorAppointment.STATUS_CHECKED_IN.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许拒绝入厂");
        }
        requireVersion(request.getVersion(), current);
        String reason = ValueFormats.requireText(request.getReason(), "拒绝原因", 1000);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_REJECTED)
                .set(VisitorAppointment::getExceptionNote, reason)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                VisitorAppointment.STATUS_REJECTED, "REJECT", operator, reason);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "REJECT",
                snapshot(current), snapshot(require(id)), reason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void abnormal(Long id, VisitorVisitReasonRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_CHECKED_IN.equals(fromStatus)
                && !VisitorAppointment.STATUS_IN_SITE.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许登记异常");
        }
        requireVersion(request.getVersion(), current);
        String reason = ValueFormats.requireText(request.getReason(), "异常说明", 1000);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_ABNORMAL)
                .set(VisitorAppointment::getExceptionNote, reason)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                VisitorAppointment.STATUS_ABNORMAL, "ABNORMAL", operator, reason);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "ABNORMAL",
                snapshot(current), snapshot(require(id)), reason, operator);
    }

    // ------------------------------------------------------------ 离访

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkout(Long id, VisitorVisitCheckoutRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        String fromStatus = current.getStatus();
        if (!VisitorAppointment.STATUS_CHECKED_IN.equals(fromStatus)
                && !VisitorAppointment.STATUS_IN_SITE.equals(fromStatus)
                && !VisitorAppointment.STATUS_ABNORMAL.equals(fromStatus)) {
            throw new ServiceException("当前状态不允许离访登记");
        }
        requireVersion(request.getVersion(), current);
        String method = normalizeChoice(request.getCheckoutMethod(), CHECKOUT_METHODS,
                VisitorCheckout.METHOD_MANUAL, "离访方式不合法");
        String result = normalizeChoice(request.getCheckoutResult(), CHECKOUT_RESULTS,
                VisitorCheckout.RESULT_NORMAL, "离访结果不合法");
        String exceptionNote = ValueFormats.trimToNull(request.getExceptionNote(), 1000, "异常说明");
        if (!VisitorCheckout.RESULT_NORMAL.equals(result) && !StringUtils.hasText(exceptionNote)) {
            throw new ServiceException("异常离访必须填写异常说明");
        }
        boolean passReturnedFlag = Boolean.TRUE.equals(request.getPassReturned());
        boolean returnIssuedPass = passReturnedFlag
                && VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus());
        boolean finalPassReturned = passReturnedFlag
                || VisitorAppointment.PASS_STATUS_RETURNED.equals(current.getPassStatus());
        LocalDateTime now = LocalDateTime.now();
        String checkoutNo = numberGenerator.next(VisitorCheckout.NUMBER_BUSINESS_TYPE, null);
        var wrapper = Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_CHECKED_OUT)
                .set(VisitorAppointment::getCheckoutNo, checkoutNo)
                .set(VisitorAppointment::getCheckoutAt, now)
                .set(VisitorAppointment::getCheckoutGateLocationId, request.getCheckoutGateLocationId())
                .set(VisitorAppointment::getCheckoutMethod, method)
                .set(VisitorAppointment::getPassReturned, finalPassReturned ? 1 : 0)
                .set(VisitorAppointment::getBelongingsChecked,
                        Boolean.TRUE.equals(request.getBelongingsChecked()) ? 1 : 0)
                .set(VisitorAppointment::getVehicleChecked,
                        Boolean.TRUE.equals(request.getVehicleChecked()) ? 1 : 0)
                .set(VisitorAppointment::getHostConfirmed,
                        Boolean.TRUE.equals(request.getHostConfirmed()) ? 1 : 0)
                .set(VisitorAppointment::getCheckoutOperatorId, operator.getOperatorId())
                .set(VisitorAppointment::getCheckoutResult, result)
                .set(VisitorAppointment::getExceptionNote, exceptionNote)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1);
        if (returnIssuedPass) {
            wrapper.set(VisitorAppointment::getPassStatus, VisitorAppointment.PASS_STATUS_RETURNED)
                    .set(VisitorAppointment::getPassReturnedAt, now)
                    .set(VisitorAppointment::getPassReturnedBy, operator.getOperatorId());
        }
        int rows = appointmentMapper.update(null, wrapper);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(AUDIT_BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                VisitorAppointment.STATUS_CHECKED_OUT, "CHECKOUT", operator, exceptionNote);
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "CHECKOUT",
                snapshot(current), snapshot(require(id)), exceptionNote, operator);
    }

    // ------------------------------------------------------------ 通行证

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void passIssue(Long id, VisitorVisitPassIssueRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.STATUS_CONFIRMED.equals(current.getStatus())
                && !VisitorAppointment.STATUS_CHECKED_IN.equals(current.getStatus())
                && !VisitorAppointment.STATUS_IN_SITE.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许发放通行证");
        }
        if (VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus())) {
            throw new ServiceException("通行证已发放，请先归还或撤销");
        }
        requireVersion(request.getVersion(), current);
        String passType = normalizeChoice(request.getPassType(), PASS_TYPES,
                VisitorPass.TYPE_TEMPORARY, "通行证类型不合法");
        String passCardNo = ValueFormats.trimToNull(request.getPassCardNo(), 64, "通行证卡号");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validFrom = VisitorDateTimes.parse(request.getValidFrom(), "生效时间");
        if (validFrom == null) {
            validFrom = now;
        }
        LocalDateTime validTo = VisitorDateTimes.parse(request.getValidTo(), "失效时间");
        if (validTo == null) {
            if (current.getExpectedLeaveAt() != null && current.getExpectedLeaveAt().isAfter(validFrom)) {
                validTo = current.getExpectedLeaveAt();
            } else {
                validTo = validFrom.plusHours(8);
            }
        }
        if (!validTo.isAfter(validFrom)) {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        String passNo = numberGenerator.next(VisitorPass.NUMBER_BUSINESS_TYPE, null);
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getPassNo, passNo)
                .set(VisitorAppointment::getPassType, passType)
                .set(VisitorAppointment::getPassCardNo, passCardNo)
                .set(VisitorAppointment::getPassIssuedAt, now)
                .set(VisitorAppointment::getPassValidFrom, validFrom)
                .set(VisitorAppointment::getPassValidTo, validTo)
                .set(VisitorAppointment::getPassStatus, VisitorAppointment.PASS_STATUS_ISSUED)
                .set(VisitorAppointment::getPassIssuedBy, operator.getOperatorId())
                .set(VisitorAppointment::getPassReturnedAt, null)
                .set(VisitorAppointment::getPassReturnedBy, null)
                .set(VisitorAppointment::getPassRevokedAt, null)
                .set(VisitorAppointment::getPassRevokedBy, null)
                .set(VisitorAppointment::getPassRevokeReason, null)
                .set(VisitorAppointment::getPassReturned, 0)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "PASS_ISSUE",
                snapshot(current), snapshot(require(id)), passNo, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void passReturn(Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus())
                && !VisitorAppointment.PASS_STATUS_LOST.equals(current.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许归还");
        }
        requireVersion(version, current);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, version)
                .set(VisitorAppointment::getPassStatus, VisitorAppointment.PASS_STATUS_RETURNED)
                .set(VisitorAppointment::getPassReturnedAt, now)
                .set(VisitorAppointment::getPassReturnedBy, operator.getOperatorId())
                .set(VisitorAppointment::getPassReturned, 1)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, version + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "PASS_RETURN",
                snapshot(current), snapshot(require(id)), null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void passRevoke(Long id, VisitorVisitReasonRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus())
                && !VisitorAppointment.PASS_STATUS_LOST.equals(current.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许撤销");
        }
        requireVersion(request.getVersion(), current);
        String reason = ValueFormats.requireText(request.getReason(), "撤销原因", 500);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getPassStatus, VisitorAppointment.PASS_STATUS_REVOKED)
                .set(VisitorAppointment::getPassRevokedAt, now)
                .set(VisitorAppointment::getPassRevokedBy, operator.getOperatorId())
                .set(VisitorAppointment::getPassRevokeReason, reason)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "PASS_REVOKE",
                snapshot(current), snapshot(require(id)), reason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void passLost(Long id, VisitorVisitReasonRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许挂失");
        }
        requireVersion(request.getVersion(), current);
        String reason = ValueFormats.requireText(request.getReason(), "挂失说明", 500);
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getPassStatus, VisitorAppointment.PASS_STATUS_LOST)
                .set(VisitorAppointment::getPassRevokeReason, reason)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "PASS_LOST",
                snapshot(current), snapshot(require(id)), reason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void passExtend(Long id, VisitorVisitPassExtendRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        VisitorAppointment current = require(id);
        if (!VisitorAppointment.PASS_STATUS_ISSUED.equals(current.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许延期");
        }
        requireVersion(request.getVersion(), current);
        LocalDateTime newValidTo = VisitorDateTimes.require(request.getValidTo(), "失效时间");
        if (current.getPassValidTo() != null && !newValidTo.isAfter(current.getPassValidTo())) {
            throw new ServiceException("延期后的失效时间必须晚于当前失效时间");
        }
        if (current.getPassValidFrom() != null && !newValidTo.isAfter(current.getPassValidFrom())) {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                .eq(VisitorAppointment::getId, id)
                .eq(VisitorAppointment::getVersionNo, request.getVersion())
                .set(VisitorAppointment::getPassValidTo, newValidTo)
                .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                .set(VisitorAppointment::getUpdatedAt, now)
                .set(VisitorAppointment::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness(AUDIT_BIZ, id, "PASS_EXTEND",
                snapshot(current), snapshot(require(id)), null, operator);
    }

    // ------------------------------------------------------------ 物品子表

    @Override
    public List<BelongingVO> listBelongings(Long appointmentId) {
        require(appointmentId);
        BelongingQuery query = new BelongingQuery();
        query.setAppointmentId(appointmentId);
        query.setPageNum(1L);
        query.setPageSize(200L);
        return belongingService.page(query).getRecords();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBelonging(Long appointmentId, BelongingRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        require(appointmentId);
        request.setAppointmentId(appointmentId);
        return belongingService.create(request, idempotencyKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveBelonging(Long appointmentId, Long belongingId, Integer version, String result, String remark) {
        require(appointmentId);
        assertBelongingInAppointment(appointmentId, belongingId);
        belongingService.approve(belongingId, version, result, remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkBelonging(Long appointmentId, Long belongingId, BelongingCheckRequest request) {
        require(appointmentId);
        assertBelongingInAppointment(appointmentId, belongingId);
        belongingService.check(belongingId, request);
    }

    private void assertBelongingInAppointment(Long appointmentId, Long belongingId) {
        if (belongingId == null) {
            throw new ServiceException("携带物品ID不能为空");
        }
        BelongingVO detail = belongingService.detail(belongingId);
        if (detail.getAppointmentId() == null || !ValueFormats.id(appointmentId).equals(detail.getAppointmentId())) {
            throw new ServiceException("携带物品不属于当前来访单");
        }
    }

    // ------------------------------------------------------------ 车辆子表

    @Override
    public List<VehicleVO> listVehicles(Long appointmentId) {
        require(appointmentId);
        VehicleQuery query = new VehicleQuery();
        query.setAppointmentId(appointmentId);
        query.setPageNum(1L);
        query.setPageSize(200L);
        return vehicleService.page(query).getRecords();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createVehicle(Long appointmentId, VehicleRequest request, String idempotencyKey) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        require(appointmentId);
        request.setAppointmentId(appointmentId);
        return vehicleService.create(request, idempotencyKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void vehicleEntry(Long appointmentId, Long vehicleId, Integer version, String entryAt) {
        require(appointmentId);
        assertVehicleInAppointment(appointmentId, vehicleId);
        vehicleService.entry(vehicleId, version, entryAt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void vehicleExit(Long appointmentId, Long vehicleId, Integer version, String exitAt) {
        require(appointmentId);
        assertVehicleInAppointment(appointmentId, vehicleId);
        vehicleService.exit(vehicleId, version, exitAt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void vehicleParking(Long appointmentId, Long vehicleId, VehicleParkingRequest request) {
        require(appointmentId);
        assertVehicleInAppointment(appointmentId, vehicleId);
        vehicleService.parking(vehicleId, request);
    }

    private void assertVehicleInAppointment(Long appointmentId, Long vehicleId) {
        if (vehicleId == null) {
            throw new ServiceException("车辆ID不能为空");
        }
        VehicleVO detail = vehicleService.detail(vehicleId);
        if (detail.getAppointmentId() == null || !ValueFormats.id(appointmentId).equals(detail.getAppointmentId())) {
            throw new ServiceException("车辆不属于当前来访单");
        }
    }

    // ------------------------------------------------------------ 内部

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

    private static String normalizeChoice(String raw, Set<String> allowed, String defaultValue, String message) {
        if (!StringUtils.hasText(raw)) {
            return defaultValue;
        }
        String value = raw.trim();
        if (!allowed.contains(value)) {
            throw new ServiceException(message);
        }
        return value;
    }

    private int resolveActualGuestCount(Long appointmentId, Integer requested, Integer existing) {
        if (requested != null && requested > 0) {
            return requested;
        }
        long guestCount = guestMapper.selectCount(Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                .eq(VisitorAppointmentGuest::getAppointmentId, appointmentId));
        if (guestCount > 0) {
            return (int) guestCount;
        }
        if (existing != null && existing > 0) {
            return existing;
        }
        return 1;
    }

    private static Map<String, Object> snapshot(VisitorAppointment a) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(a.getId()));
        map.put("appointmentNo", a.getAppointmentNo());
        map.put("status", a.getStatus());
        map.put("actualGuestCount", a.getActualGuestCount());
        map.put("checkinNo", a.getCheckinNo());
        map.put("checkinAt", ValueFormats.dateTime(a.getCheckinAt()));
        map.put("checkinMethod", a.getCheckinMethod());
        map.put("checkinRemark", a.getCheckinRemark());
        map.put("identityVerified", a.getIdentityVerified());
        map.put("checkoutNo", a.getCheckoutNo());
        map.put("checkoutAt", ValueFormats.dateTime(a.getCheckoutAt()));
        map.put("checkoutResult", a.getCheckoutResult());
        map.put("exceptionNote", a.getExceptionNote());
        map.put("passNo", a.getPassNo());
        map.put("passType", a.getPassType());
        map.put("passStatus", a.getPassStatus());
        map.put("passValidFrom", ValueFormats.dateTime(a.getPassValidFrom()));
        map.put("passValidTo", ValueFormats.dateTime(a.getPassValidTo()));
        map.put("passReturned", a.getPassReturned());
        map.put("versionNo", a.getVersionNo());
        return map;
    }
}
