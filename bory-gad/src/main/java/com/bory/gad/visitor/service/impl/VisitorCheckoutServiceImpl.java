package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorCheckout;
import com.bory.gad.visitor.domain.VisitorCheckoutCheck;
import com.bory.gad.visitor.domain.VisitorIdentity;
import com.bory.gad.visitor.domain.VisitorPass;
import com.bory.gad.visitor.domain.VisitorPassHistory;
import com.bory.gad.visitor.domain.VisitorVehicle;
import com.bory.gad.visitor.dto.CheckoutCheckInput;
import com.bory.gad.visitor.dto.CheckoutOverdueVerifyRequest;
import com.bory.gad.visitor.dto.CheckoutQuery;
import com.bory.gad.visitor.dto.CheckoutRequest;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorCheckoutCheckMapper;
import com.bory.gad.visitor.mapper.VisitorCheckoutMapper;
import com.bory.gad.visitor.mapper.VisitorIdentityMapper;
import com.bory.gad.visitor.mapper.VisitorPassHistoryMapper;
import com.bory.gad.visitor.mapper.VisitorPassMapper;
import com.bory.gad.visitor.mapper.VisitorVehicleMapper;
import com.bory.gad.visitor.service.VisitorCheckoutService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.CheckoutCheckVO;
import com.bory.gad.visitor.vo.CheckoutVO;
import com.bory.gad.visitor.vo.PendingOverdueVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 访客离厂登记、超时核实与出口刷证自动离厂（GAD-05 05.10）。
 *
 * <p>离厂判定：有 MISSING/DIFFERENT 核对项或异常说明 → EXCEPTION；有未归还通行证（未勾选归还）或未离场车辆
 * → REQUIRES_REVIEW；到访登记处于 ABNORMAL 时至少 REQUIRES_REVIEW；否则 NORMAL。
 * 离厂后：通行证（勾选归还时）置 RETURNED 并追加变更历史，到访登记置 CHECKED_OUT，来访单置 COMPLETED，
 * 访客证件资料清到期时间（离厂后 30 天）。
 */
@Service
public class VisitorCheckoutServiceImpl implements VisitorCheckoutService {

    private static final String BIZ = VisitorCheckout.NUMBER_BUSINESS_TYPE;

    private static final String IDEM_CREATE = "VISITOR_CHECKOUT_CREATE";

    private static final int PAGE_MAX_SIZE = 200;

    private static final int VISITOR_DATA_RETENTION_DAYS = 30;

    private static final int OVERDUE_HOURS = 2;

    private static final Set<String> METHODS = new HashSet<>(Arrays.asList(
            VisitorCheckout.METHOD_MANUAL, VisitorCheckout.METHOD_CARD, VisitorCheckout.METHOD_DEVICE,
            VisitorCheckout.METHOD_QR, VisitorCheckout.METHOD_OTHER));

    private static final Set<String> CHECK_RESULTS = new HashSet<>(Arrays.asList(
            VisitorCheckoutCheck.RESULT_MATCHED, VisitorCheckoutCheck.RESULT_MISSING,
            VisitorCheckoutCheck.RESULT_DIFFERENT, VisitorCheckoutCheck.RESULT_EXEMPTED));

    private final VisitorCheckoutMapper checkoutMapper;

    private final VisitorCheckoutCheckMapper checkoutCheckMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final VisitorPassMapper passMapper;

    private final VisitorPassHistoryMapper passHistoryMapper;

    private final VisitorVehicleMapper vehicleMapper;

    private final VisitorAppointmentMapper appointmentMapper;

    private final VisitorIdentityMapper identityMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorCheckoutServiceImpl(VisitorCheckoutMapper checkoutMapper,
                                      VisitorCheckoutCheckMapper checkoutCheckMapper,
                                      VisitorCheckinMapper checkinMapper,
                                      VisitorPassMapper passMapper,
                                      VisitorPassHistoryMapper passHistoryMapper,
                                      VisitorVehicleMapper vehicleMapper,
                                      VisitorAppointmentMapper appointmentMapper,
                                      VisitorIdentityMapper identityMapper,
                                      CompanyScopeResolver companyScopeResolver,
                                      IdempotencyGuard idempotencyGuard,
                                      BusinessNumberGenerator numberGenerator,
                                      VisitorAuditSupport visitorAuditSupport) {
        this.checkoutMapper = checkoutMapper;
        this.checkoutCheckMapper = checkoutCheckMapper;
        this.checkinMapper = checkinMapper;
        this.passMapper = passMapper;
        this.passHistoryMapper = passHistoryMapper;
        this.vehicleMapper = vehicleMapper;
        this.appointmentMapper = appointmentMapper;
        this.identityMapper = identityMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------ 读

    @Override
    public IPage<CheckoutVO> page(CheckoutQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<VisitorCheckout> wrapper = Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getCheckoutResult()), VisitorCheckout::getCheckoutResult,
                        trim(query.getCheckoutResult()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.like(VisitorCheckout::getCheckoutNo, keyword);
        }
        LocalDateTime dateFrom = VisitorDateTimes.parse(query.getDateFrom(), "离厂时间起");
        if (dateFrom != null) {
            wrapper.ge(VisitorCheckout::getCheckoutAt, dateFrom);
        }
        String rawDateTo = trim(query.getDateTo());
        LocalDateTime dateTo = VisitorDateTimes.parse(rawDateTo, "离厂时间止");
        if (dateTo != null) {
            if (rawDateTo.length() <= 10) {
                wrapper.lt(VisitorCheckout::getCheckoutAt, dateTo.plusDays(1));
            } else {
                wrapper.le(VisitorCheckout::getCheckoutAt, dateTo);
            }
        }
        wrapper.orderByDesc(VisitorCheckout::getCheckoutAt).orderByDesc(VisitorCheckout::getId);
        IPage<VisitorCheckout> result = checkoutMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<Long, VisitorCheckin> checkinMap = loadCheckins(companyId, result.getRecords());
        Page<CheckoutVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        List<CheckoutVO> records = new ArrayList<>();
        for (VisitorCheckout row : result.getRecords()) {
            VisitorCheckin checkin = row.getCheckinId() == null ? null : checkinMap.get(row.getCheckinId());
            records.add(toVO(row, checkin, null));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    public CheckoutVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorCheckout current = require(companyId, id);
        VisitorCheckin checkin = current.getCheckinId() == null ? null
                : checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, current.getCheckinId()));
        List<VisitorCheckoutCheck> checks = checkoutCheckMapper.selectList(
                Wrappers.<VisitorCheckoutCheck>lambdaQuery()
                        .eq(VisitorCheckoutCheck::getCompanyId, companyId)
                        .eq(VisitorCheckoutCheck::getCheckoutId, id)
                        .orderByAsc(VisitorCheckoutCheck::getId));
        List<CheckoutCheckVO> checkVos = new ArrayList<>();
        for (VisitorCheckoutCheck check : checks) {
            checkVos.add(toCheckVO(check));
        }
        return toVO(current, checkin, checkVos);
    }

    @Override
    public List<PendingOverdueVO> pendingOverdue(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime threshold = now.minusHours(OVERDUE_HOURS);
        List<VisitorCheckin> overdue = checkinMapper.selectList(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .in(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN, VisitorCheckin.STATUS_IN_SITE)
                .isNotNull(VisitorCheckin::getExpectedLeaveAt)
                .lt(VisitorCheckin::getExpectedLeaveAt, threshold)
                .orderByAsc(VisitorCheckin::getExpectedLeaveAt));
        if (overdue.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> checkinIds = new ArrayList<>();
        for (VisitorCheckin checkin : overdue) {
            checkinIds.add(checkin.getId());
        }
        List<VisitorCheckout> existingList = checkoutMapper.selectList(Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .in(VisitorCheckout::getCheckinId, checkinIds));
        Set<Long> checkedOutIds = new HashSet<>();
        for (VisitorCheckout checkout : existingList) {
            if (checkout.getCheckinId() != null) {
                checkedOutIds.add(checkout.getCheckinId());
            }
        }
        List<PendingOverdueVO> result = new ArrayList<>();
        for (VisitorCheckin checkin : overdue) {
            if (checkedOutIds.contains(checkin.getId())) {
                continue;
            }
            PendingOverdueVO vo = new PendingOverdueVO();
            vo.setCheckinId(ValueFormats.id(checkin.getId()));
            vo.setCheckinNo(checkin.getCheckinNo());
            vo.setVisitorId(ValueFormats.id(checkin.getVisitorId()));
            vo.setVisitorName(checkin.getVisitorName());
            vo.setOrganizationName(checkin.getOrganizationName());
            vo.setHostEmployeeId(ValueFormats.id(checkin.getHostEmployeeId()));
            vo.setCheckinAt(ValueFormats.dateTime(checkin.getCheckinAt()));
            vo.setExpectedLeaveAt(ValueFormats.dateTime(checkin.getExpectedLeaveAt()));
            long hours = Duration.between(checkin.getExpectedLeaveAt(), now).toHours();
            vo.setOverdueHours(String.valueOf(hours));
            result.add(vo);
        }
        return result;
    }

    // ------------------------------------------------------------ 写

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CheckoutRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        LocalDateTime checkoutAt = VisitorDateTimes.orNow(request.getCheckoutAt(), "离厂时间");
        String checkoutMethod = StringUtils.hasText(request.getCheckoutMethod())
                ? request.getCheckoutMethod().trim() : VisitorCheckout.METHOD_MANUAL;
        if (!METHODS.contains(checkoutMethod)) {
            throw new ServiceException("离厂登记方式不合法");
        }
        boolean passReturned = Boolean.TRUE.equals(request.getPassReturned());
        boolean belongingsChecked = Boolean.TRUE.equals(request.getBelongingsChecked());
        boolean vehicleChecked = Boolean.TRUE.equals(request.getVehicleChecked());
        boolean hostConfirmed = Boolean.TRUE.equals(request.getHostConfirmed());
        String exceptionNote = ValueFormats.trimToNull(request.getExceptionNote(), 1000, "异常说明");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        List<NormalizedCheck> checks = normalizeChecks(request.getChecks());

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String rawCheckoutAt = request.getCheckoutAt() == null ? "" : request.getCheckoutAt().trim();
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(checkinId), rawCheckoutAt));
        Long replay = idempotencyGuard.findReplayResult(IDEM_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_ABNORMAL.equals(checkin.getStatus())) {
            throw new ServiceException("当前到访状态不允许办理离厂");
        }
        Long checkoutId = doCreateCheckout(companyId, checkin, checkoutAt, request.getCheckoutGateLocationId(),
                checkoutMethod, passReturned, belongingsChecked, vehicleChecked, hostConfirmed,
                exceptionNote, remark, checks, operator, true);
        idempotencyGuard.record(IDEM_CREATE, key, fingerprint, checkoutId, companyId, operator.getOperatorId());
        return checkoutId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long overdueVerify(CheckoutOverdueVerifyRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        LocalDateTime verifiedLeaveAt = VisitorDateTimes.require(request.getVerifiedLeaveAt(), "核实离开时间");
        String verifyRemark = ValueFormats.requireText(request.getRemark(), "核实说明", 500);
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())) {
            throw new ServiceException("当前到访状态不允许核实离访");
        }
        VisitorCheckout existing = checkoutMapper.selectOne(Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .eq(VisitorCheckout::getCheckinId, checkinId));
        if (existing != null) {
            throw new ServiceException("该到访已登记离厂");
        }
        String mergedRemark = "超时核实离访：" + verifyRemark;
        if (mergedRemark.length() > 500) {
            mergedRemark = mergedRemark.substring(0, 500);
        }
        return doCreateCheckout(companyId, checkin, verifiedLeaveAt, request.getCheckoutGateLocationId(),
                VisitorCheckout.METHOD_MANUAL, false, true, false, false,
                null, mergedRemark, Collections.emptyList(), operator, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long autoCheckoutByExit(Long companyId, Long checkinId, Long gateLocationId, LocalDateTime exitAt,
                                   OperatorContext operator) {
        if (companyId == null || checkinId == null) {
            return null;
        }
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId));
        if (checkin == null) {
            return null;
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_ABNORMAL.equals(checkin.getStatus())) {
            return null;
        }
        VisitorCheckout existing = checkoutMapper.selectOne(Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .eq(VisitorCheckout::getCheckinId, checkinId));
        if (existing != null) {
            return existing.getId();
        }
        OperatorContext effectiveOperator = operator != null ? operator : OperatorContext.current();
        LocalDateTime actualExitAt = exitAt == null ? LocalDateTime.now() : exitAt;
        return doCreateCheckout(companyId, checkin, actualExitAt, gateLocationId,
                VisitorCheckout.METHOD_DEVICE, false, true, false, false,
                null, "出口刷证自动离厂", Collections.emptyList(), effectiveOperator, false);
    }

    // ------------------------------------------------------------ 核心编排

    /**
     * 离厂落库核心：写离厂单、核对明细、回写通行证/到访登记/来访单/证件清理期并落审计。
     *
     * @param requireStatusStrict true=人工录入与超时核实（已有离厂记录直接报错）；false=出口刷证自动离厂（幂等返回既有ID）
     */
    private Long doCreateCheckout(Long companyId, VisitorCheckin checkin, LocalDateTime checkoutAt,
                                  Long checkoutGateLocationId, String checkoutMethod,
                                  boolean passReturned, boolean belongingsChecked, boolean vehicleChecked,
                                  boolean hostConfirmed, String exceptionNote, String remark,
                                  List<NormalizedCheck> checks, OperatorContext operator,
                                  boolean requireStatusStrict) {
        Long checkinId = checkin.getId();
        VisitorCheckout existing = checkoutMapper.selectOne(Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .eq(VisitorCheckout::getCheckinId, checkinId));
        if (existing != null) {
            if (requireStatusStrict) {
                throw new ServiceException("该到访已登记离厂");
            }
            return existing.getId();
        }
        List<VisitorPass> activePasses = passMapper.selectList(Wrappers.<VisitorPass>lambdaQuery()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getCheckinId, checkinId)
                .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE));
        List<VisitorVehicle> openVehicles = vehicleMapper.selectList(Wrappers.<VisitorVehicle>lambdaQuery()
                .eq(VisitorVehicle::getCompanyId, companyId)
                .eq(VisitorVehicle::getCheckinId, checkinId)
                .in(VisitorVehicle::getVehicleStatus, VisitorVehicle.STATUS_ENTERED, VisitorVehicle.STATUS_PARKED));
        boolean abnormalCheck = false;
        for (NormalizedCheck check : checks) {
            if (VisitorCheckoutCheck.RESULT_MISSING.equals(check.checkResult)
                    || VisitorCheckoutCheck.RESULT_DIFFERENT.equals(check.checkResult)) {
                abnormalCheck = true;
                break;
            }
        }
        String checkoutResult;
        if (abnormalCheck || exceptionNote != null) {
            checkoutResult = VisitorCheckout.RESULT_EXCEPTION;
        } else if ((!activePasses.isEmpty() && !passReturned) || !openVehicles.isEmpty()) {
            checkoutResult = VisitorCheckout.RESULT_REQUIRES_REVIEW;
        } else {
            checkoutResult = VisitorCheckout.RESULT_NORMAL;
        }
        if (VisitorCheckin.STATUS_ABNORMAL.equals(checkin.getStatus())
                && (VisitorCheckout.RESULT_NORMAL.equals(checkoutResult)
                || VisitorCheckout.RESULT_REQUIRES_REVIEW.equals(checkoutResult))) {
            checkoutResult = VisitorCheckout.RESULT_REQUIRES_REVIEW;
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorCheckout checkout = new VisitorCheckout();
        checkout.setCompanyId(companyId);
        checkout.setCheckoutNo(numberGenerator.next(BIZ, null));
        checkout.setCheckinId(checkinId);
        checkout.setVisitorId(checkin.getVisitorId());
        checkout.setCheckoutAt(checkoutAt);
        checkout.setCheckoutGateLocationId(checkoutGateLocationId);
        checkout.setCheckoutMethod(checkoutMethod);
        checkout.setPassReturned(passReturned ? 1 : 0);
        checkout.setBelongingsChecked(belongingsChecked ? 1 : 0);
        checkout.setVehicleChecked(vehicleChecked ? 1 : 0);
        checkout.setHostConfirmed(hostConfirmed ? 1 : 0);
        checkout.setCheckoutOperatorId(operator.getOperatorId());
        checkout.setCheckoutResult(checkoutResult);
        checkout.setExceptionNote(exceptionNote);
        checkout.setRemark(remark);
        checkout.setCreatedAt(now);
        checkout.setUpdatedBy(operator.getOperatorId());
        checkout.setUpdatedAt(now);
        checkout.setVersionNo(1);
        checkoutMapper.insert(checkout);
        Long checkoutId = checkout.getId();

        for (NormalizedCheck check : checks) {
            VisitorCheckoutCheck entity = new VisitorCheckoutCheck();
            entity.setCompanyId(companyId);
            entity.setCheckoutId(checkoutId);
            entity.setCheckItemType(check.checkItemType);
            entity.setSourceRecordId(check.sourceRecordId);
            entity.setCheckResult(check.checkResult);
            entity.setCheckDescription(check.checkDescription);
            entity.setCheckedBy(operator.getOperatorId());
            entity.setCheckedAt(now);
            entity.setCreatedAt(now);
            checkoutCheckMapper.insert(entity);
        }

        if (passReturned && !activePasses.isEmpty()) {
            for (VisitorPass pass : activePasses) {
                Map<String, Object> before = passSnapshot(pass);
                int rows = passMapper.update(null, Wrappers.<VisitorPass>lambdaUpdate()
                        .eq(VisitorPass::getCompanyId, companyId)
                        .eq(VisitorPass::getId, pass.getId())
                        .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                        .set(VisitorPass::getPassStatus, VisitorPass.STATUS_RETURNED)
                        .set(VisitorPass::getReturnedAt, checkoutAt)
                        .set(VisitorPass::getReturnedBy, operator.getOperatorId())
                        .set(VisitorPass::getUpdatedBy, operator.getOperatorId())
                        .set(VisitorPass::getUpdatedAt, now)
                        .setSql("version_no = version_no + 1"));
                if (rows == 0) {
                    throw new ServiceException("通行证状态已变更，请刷新后重试");
                }
                VisitorPass afterPass = new VisitorPass();
                afterPass.setId(pass.getId());
                afterPass.setPassNo(pass.getPassNo());
                afterPass.setCheckinId(pass.getCheckinId());
                afterPass.setPassStatus(VisitorPass.STATUS_RETURNED);
                afterPass.setReturnedAt(checkoutAt);
                afterPass.setReturnedBy(operator.getOperatorId());
                VisitorPassHistory history = new VisitorPassHistory();
                history.setCompanyId(companyId);
                history.setPassId(pass.getId());
                history.setChangeType(VisitorPassHistory.CHANGE_RETURN);
                history.setBeforeSnapshot(visitorAuditSupport.toJson(before));
                history.setAfterSnapshot(visitorAuditSupport.toJson(passSnapshot(afterPass)));
                history.setChangeReason("离厂归还");
                history.setOperatorId(operator.getOperatorId());
                history.setOperatedAt(now);
                history.setCreatedAt(now);
                passHistoryMapper.insert(history);
            }
        }

        int checkinRows = checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId)
                .in(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN,
                        VisitorCheckin.STATUS_IN_SITE, VisitorCheckin.STATUS_ABNORMAL)
                .set(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_OUT)
                .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                .set(VisitorCheckin::getUpdatedAt, now)
                .setSql("version_no = version_no + 1"));
        if (checkinRows == 0) {
            throw new ServiceException("到访状态已变更，不能离厂");
        }

        if (checkin.getAppointmentId() != null) {
            appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                    .eq(VisitorAppointment::getCompanyId, companyId)
                    .eq(VisitorAppointment::getId, checkin.getAppointmentId())
                    .in(VisitorAppointment::getStatus, VisitorAppointment.STATUS_ARRIVED,
                            VisitorAppointment.STATUS_CONFIRMED)
                    .set(VisitorAppointment::getStatus, VisitorAppointment.STATUS_COMPLETED)
                    .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorAppointment::getUpdatedAt, now)
                    .setSql("version_no = version_no + 1"));
        }

        if (checkin.getVisitorId() != null) {
            identityMapper.update(null, Wrappers.<VisitorIdentity>lambdaUpdate()
                    .eq(VisitorIdentity::getCompanyId, companyId)
                    .eq(VisitorIdentity::getVisitorId, checkin.getVisitorId())
                    .isNull(VisitorIdentity::getClearDueAt)
                    .isNull(VisitorIdentity::getClearedAt)
                    .set(VisitorIdentity::getClearDueAt, checkoutAt.plusDays(VISITOR_DATA_RETENTION_DAYS))
                    .set(VisitorIdentity::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorIdentity::getUpdatedAt, LocalDateTime.now()));
        }

        visitorAuditSupport.logBusiness(companyId, BIZ, checkoutId, "CREATE", null,
                checkoutSnapshot(checkout), null, operator);
        return checkoutId;
    }

    // ------------------------------------------------------------ 内部

    private VisitorCheckout require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或离厂登记ID");
        }
        VisitorCheckout current = checkoutMapper.selectOne(Wrappers.<VisitorCheckout>lambdaQuery()
                .eq(VisitorCheckout::getCompanyId, companyId)
                .eq(VisitorCheckout::getId, id));
        if (current == null) {
            throw new ServiceException("离厂登记不存在或无权访问");
        }
        return current;
    }

    private Map<Long, VisitorCheckin> loadCheckins(Long companyId, List<VisitorCheckout> rows) {
        Map<Long, VisitorCheckin> map = new HashMap<>();
        if (rows == null || rows.isEmpty()) {
            return map;
        }
        Set<Long> ids = new HashSet<>();
        for (VisitorCheckout row : rows) {
            if (row.getCheckinId() != null) {
                ids.add(row.getCheckinId());
            }
        }
        if (ids.isEmpty()) {
            return map;
        }
        List<VisitorCheckin> checkins = checkinMapper.selectList(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .in(VisitorCheckin::getId, ids));
        for (VisitorCheckin checkin : checkins) {
            map.put(checkin.getId(), checkin);
        }
        return map;
    }

    private static List<NormalizedCheck> normalizeChecks(List<CheckoutCheckInput> inputs) {
        List<NormalizedCheck> list = new ArrayList<>();
        if (inputs == null || inputs.isEmpty()) {
            return list;
        }
        for (CheckoutCheckInput input : inputs) {
            if (input == null) {
                continue;
            }
            String checkItemType = ValueFormats.requireText(input.getCheckItemType(), "核对项类型", 24);
            String checkResult = ValueFormats.requireText(input.getCheckResult(), "核对结果", 20);
            if (!CHECK_RESULTS.contains(checkResult)) {
                throw new ServiceException("核对结果只能为 MATCHED、MISSING、DIFFERENT 或 EXEMPTED");
            }
            String checkDescription = ValueFormats.trimToNull(input.getCheckDescription(), 1000, "核对说明");
            list.add(new NormalizedCheck(checkItemType, input.getSourceRecordId(), checkResult, checkDescription));
        }
        return list;
    }

    private static Map<String, Object> checkoutSnapshot(VisitorCheckout e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(e.getId()));
        map.put("companyId", ValueFormats.id(e.getCompanyId()));
        map.put("checkoutNo", e.getCheckoutNo());
        map.put("checkinId", ValueFormats.id(e.getCheckinId()));
        map.put("visitorId", ValueFormats.id(e.getVisitorId()));
        map.put("checkoutAt", ValueFormats.dateTime(e.getCheckoutAt()));
        map.put("checkoutGateLocationId", ValueFormats.id(e.getCheckoutGateLocationId()));
        map.put("checkoutMethod", e.getCheckoutMethod());
        map.put("passReturned", e.getPassReturned());
        map.put("belongingsChecked", e.getBelongingsChecked());
        map.put("vehicleChecked", e.getVehicleChecked());
        map.put("hostConfirmed", e.getHostConfirmed());
        map.put("checkoutOperatorId", ValueFormats.id(e.getCheckoutOperatorId()));
        map.put("checkoutResult", e.getCheckoutResult());
        map.put("exceptionNote", e.getExceptionNote());
        map.put("remark", e.getRemark());
        map.put("versionNo", e.getVersionNo());
        return map;
    }

    private static Map<String, Object> passSnapshot(VisitorPass p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(p.getId()));
        map.put("passNo", p.getPassNo());
        map.put("checkinId", ValueFormats.id(p.getCheckinId()));
        map.put("passStatus", p.getPassStatus());
        map.put("returnedAt", ValueFormats.dateTime(p.getReturnedAt()));
        map.put("returnedBy", ValueFormats.id(p.getReturnedBy()));
        return map;
    }

    private static CheckoutVO toVO(VisitorCheckout e, VisitorCheckin checkin, List<CheckoutCheckVO> checks) {
        CheckoutVO vo = new CheckoutVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setCheckoutNo(e.getCheckoutNo());
        vo.setCheckinId(ValueFormats.id(e.getCheckinId()));
        vo.setVisitorId(ValueFormats.id(e.getVisitorId() != null ? e.getVisitorId()
                : (checkin == null ? null : checkin.getVisitorId())));
        if (checkin != null) {
            vo.setCheckinNo(checkin.getCheckinNo());
            vo.setVisitorName(checkin.getVisitorName());
            vo.setOrganizationName(checkin.getOrganizationName());
        }
        vo.setCheckoutAt(ValueFormats.dateTime(e.getCheckoutAt()));
        vo.setCheckoutGateLocationId(ValueFormats.id(e.getCheckoutGateLocationId()));
        vo.setCheckoutMethod(e.getCheckoutMethod());
        vo.setPassReturned(e.getPassReturned() != null && e.getPassReturned() == 1);
        vo.setBelongingsChecked(e.getBelongingsChecked() != null && e.getBelongingsChecked() == 1);
        vo.setVehicleChecked(e.getVehicleChecked() != null && e.getVehicleChecked() == 1);
        vo.setHostConfirmed(e.getHostConfirmed() != null && e.getHostConfirmed() == 1);
        vo.setCheckoutOperatorId(ValueFormats.id(e.getCheckoutOperatorId()));
        vo.setCheckoutResult(e.getCheckoutResult());
        vo.setExceptionNote(e.getExceptionNote());
        vo.setRemark(e.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        vo.setChecks(checks);
        return vo;
    }

    private static CheckoutCheckVO toCheckVO(VisitorCheckoutCheck e) {
        CheckoutCheckVO vo = new CheckoutCheckVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCheckoutId(ValueFormats.id(e.getCheckoutId()));
        vo.setCheckItemType(e.getCheckItemType());
        vo.setSourceRecordId(ValueFormats.id(e.getSourceRecordId()));
        vo.setCheckResult(e.getCheckResult());
        vo.setCheckDescription(e.getCheckDescription());
        vo.setCheckedBy(ValueFormats.id(e.getCheckedBy()));
        vo.setCheckedAt(ValueFormats.dateTime(e.getCheckedAt()));
        return vo;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** 规范化后的离厂核对项。 */
    private static final class NormalizedCheck {

        private final String checkItemType;

        private final Long sourceRecordId;

        private final String checkResult;

        private final String checkDescription;

        private NormalizedCheck(String checkItemType, Long sourceRecordId, String checkResult,
                                String checkDescription) {
            this.checkItemType = checkItemType;
            this.sourceRecordId = sourceRecordId;
            this.checkResult = checkResult;
            this.checkDescription = checkDescription;
        }
    }
}
