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
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorAppointmentGuest;
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorCheckinCompanion;
import com.bory.gad.visitor.domain.VisitorIdentity;
import com.bory.gad.visitor.dto.VisitorCheckinCompanionInput;
import com.bory.gad.visitor.dto.VisitorCheckinQuery;
import com.bory.gad.visitor.dto.VisitorCheckinRequest;
import com.bory.gad.visitor.dto.VisitorCheckinUpdateRequest;
import com.bory.gad.visitor.mapper.VisitorAppointmentGuestMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinCompanionMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorIdentityMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorCheckinService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorCheckinCompanionVO;
import com.bory.gad.visitor.vo.VisitorCheckinVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 05.6 入访登记：登记（含同行人）/ 修改 / 确认入厂 / 拒绝入厂 / 标记异常。
 */
@Service
public class VisitorCheckinServiceImpl implements VisitorCheckinService {

    private static final int PAGE_MAX_SIZE = 200;

    private static final String BIZ_TYPE = "VISITOR_CHECKIN";

    private static final String BIZ_CREATE = VisitorCheckin.NUMBER_BUSINESS_TYPE;

    private static final Set<String> CHECKIN_METHODS = new HashSet<>(Arrays.asList(
            VisitorCheckin.METHOD_MANUAL, VisitorCheckin.METHOD_QR, VisitorCheckin.METHOD_CARD,
            VisitorCheckin.METHOD_DEVICE, VisitorCheckin.METHOD_OTHER));

    private final VisitorCheckinMapper checkinMapper;

    private final VisitorCheckinCompanionMapper companionMapper;

    private final VisitorAppointmentMapper appointmentMapper;

    private final VisitorAppointmentGuestMapper appointmentGuestMapper;

    private final VisitorMapper visitorMapper;

    private final VisitorIdentityMapper identityMapper;

    private final VisitorIdentityCrypto identityCrypto;

    private final VisitorAuditSupport auditSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    public VisitorCheckinServiceImpl(VisitorCheckinMapper checkinMapper,
                                     VisitorCheckinCompanionMapper companionMapper,
                                     VisitorAppointmentMapper appointmentMapper,
                                     VisitorAppointmentGuestMapper appointmentGuestMapper,
                                     VisitorMapper visitorMapper,
                                     VisitorIdentityMapper identityMapper,
                                     VisitorIdentityCrypto identityCrypto,
                                     VisitorAuditSupport auditSupport,
                                     BusinessNumberGenerator numberGenerator,
                                     AuditTrail auditTrail,
                                     CompanyScopeResolver companyScopeResolver,
                                     IdempotencyGuard idempotencyGuard) {
        this.checkinMapper = checkinMapper;
        this.companionMapper = companionMapper;
        this.appointmentMapper = appointmentMapper;
        this.appointmentGuestMapper = appointmentGuestMapper;
        this.visitorMapper = visitorMapper;
        this.identityMapper = identityMapper;
        this.identityCrypto = identityCrypto;
        this.auditSupport = auditSupport;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VisitorCheckinVO> page(VisitorCheckinQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();

        LambdaQueryWrapper<VisitorCheckin> wrapper = Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), VisitorCheckin::getStatus, trim(query.getStatus()))
                .eq(query.getHostEmployeeId() != null, VisitorCheckin::getHostEmployeeId, query.getHostEmployeeId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorCheckin::getCheckinNo, keyword)
                    .or().like(VisitorCheckin::getVisitorName, keyword)
                    .or().like(VisitorCheckin::getOrganizationName, keyword));
        }
        LocalDateTime dateFrom = VisitorDateTimes.parse(query.getDateFrom(), "开始日期");
        LocalDateTime dateTo = VisitorDateTimes.parse(query.getDateTo(), "结束日期");
        if (dateFrom != null) {
            wrapper.ge(VisitorCheckin::getCheckinAt, dateFrom);
        }
        if (dateTo != null) {
            if (isDateOnly(query.getDateTo())) {
                wrapper.lt(VisitorCheckin::getCheckinAt, dateTo.plusDays(1));
            } else {
                wrapper.le(VisitorCheckin::getCheckinAt, dateTo);
            }
        }
        wrapper.orderByDesc(VisitorCheckin::getCheckinAt).orderByDesc(VisitorCheckin::getId);
        IPage<VisitorCheckin> source = checkinMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(this::toVO);
    }

    @Override
    public VisitorCheckinVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorCheckin current = require(companyId, id);
        VisitorCheckinVO vo = toVO(current);
        List<VisitorCheckinCompanion> companions = companionMapper.selectList(
                Wrappers.<VisitorCheckinCompanion>lambdaQuery()
                        .eq(VisitorCheckinCompanion::getCompanyId, companyId)
                        .eq(VisitorCheckinCompanion::getCheckinId, current.getId())
                        .orderByAsc(VisitorCheckinCompanion::getId));
        List<VisitorCheckinCompanionVO> companionVOs = new ArrayList<>();
        for (VisitorCheckinCompanion companion : companions) {
            companionVOs.add(toCompanionVO(companion));
        }
        vo.setCompanions(companionVOs);
        return vo;
    }

    // ------------------------------------------------------------ 入访登记

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorCheckinRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(request.getAppointmentId()), str(request.getAppointmentGuestId()),
                str(request.getVisitorId()), str(request.getExpectedLeaveAt())));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        Long appointmentId = ValueFormats.requireId(request.getAppointmentId(), "来访单");
        VisitorAppointment appt = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getCompanyId, companyId)
                .eq(VisitorAppointment::getId, appointmentId)
                .last("LIMIT 1"));
        if (appt == null) {
            throw new ServiceException("来访单不存在");
        }
        if (!"CONFIRMED".equals(appt.getStatus())) {
            throw new ServiceException("来访单未确认，不能登记入访");
        }
        VisitorAppointmentGuest guest = null;
        if (request.getAppointmentGuestId() != null) {
            guest = appointmentGuestMapper.selectOne(Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                    .eq(VisitorAppointmentGuest::getCompanyId, companyId)
                    .eq(VisitorAppointmentGuest::getId, request.getAppointmentGuestId())
                    .eq(VisitorAppointmentGuest::getAppointmentId, appointmentId)
                    .last("LIMIT 1"));
            if (guest == null) {
                throw new ServiceException("来访人员明细不存在");
            }
        }

        Long visitorId = request.getVisitorId() != null ? request.getVisitorId() : appt.getVisitorId();
        if (visitorId == null) {
            throw new ServiceException("请先完成身份核验建档");
        }
        Visitor visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getCompanyId, companyId)
                .eq(Visitor::getId, visitorId)
                .last("LIMIT 1"));
        if (visitor == null) {
            throw new ServiceException("访客档案不存在");
        }
        if ("MERGED".equals(visitor.getVisitorStatus())) {
            throw new ServiceException("访客档案已合并，请使用合并后的档案");
        }
        if (!"ACTIVE".equals(visitor.getVisitorStatus())) {
            throw new ServiceException("访客档案状态异常，不能登记入访");
        }

        Long duplicate = checkinMapper.selectCount(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getAppointmentId, appointmentId)
                .eq(request.getAppointmentGuestId() != null, VisitorCheckin::getAppointmentGuestId,
                        request.getAppointmentGuestId())
                .in(VisitorCheckin::getStatus,
                        Arrays.asList(VisitorCheckin.STATUS_CHECKED_IN, VisitorCheckin.STATUS_IN_SITE)));
        if (duplicate != null && duplicate > 0L) {
            throw new ServiceException("该访客已登记入访，请勿重复登记");
        }

        VisitorIdentity primaryIdentity = resolvePrimaryIdentity(companyId, visitor.getId());
        String identityType = guest != null && hasText(guest.getIdentityType())
                ? guest.getIdentityType()
                : (primaryIdentity != null ? primaryIdentity.getDocType() : null);
        String identityHash = guest != null && hasText(guest.getIdentityHash())
                ? guest.getIdentityHash()
                : (primaryIdentity != null ? primaryIdentity.getDocNoHash() : null);

        if (checkinMapper.countActiveDenyRestriction(companyId, visitor.getId(), identityHash,
                visitor.getMobileHash()) > 0) {
            throw new ServiceException("该访客在限制名单中，禁止登记入访");
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorCheckin checkin = new VisitorCheckin();
        checkin.setCompanyId(companyId);
        checkin.setCheckinNo(numberGenerator.next(BIZ_CREATE, null));
        checkin.setAppointmentId(appointmentId);
        checkin.setAppointmentGuestId(request.getAppointmentGuestId());
        checkin.setVisitorId(visitor.getId());
        checkin.setVisitorName(hasText(visitor.getVisitorName()) ? visitor.getVisitorName() : appt.getVisitorName());
        checkin.setVisitorMobile(hasText(visitor.getMobileEnc())
                ? identityCrypto.maskMobile(identityCrypto.decryptSecret(visitor.getMobileEnc())) : null);
        checkin.setOrganizationName(hasText(visitor.getUnitName()) ? visitor.getUnitName() : appt.getVisitorOrgName());
        checkin.setIdentityType(identityType);
        checkin.setIdentityHash(identityHash);
        checkin.setHostEmployeeId(request.getHostEmployeeId() != null
                ? request.getHostEmployeeId() : appt.getHostEmployeeId());
        checkin.setHostDeptId(request.getHostDeptId() != null ? request.getHostDeptId() : appt.getHostDeptId());
        checkin.setVisitLocationId(request.getVisitLocationId() != null
                ? request.getVisitLocationId() : appt.getVisitLocationId());
        checkin.setEntryGateLocationId(request.getEntryGateLocationId() != null
                ? request.getEntryGateLocationId() : appt.getEntryGateLocationId());
        checkin.setCheckinAt(now);
        String checkinMethod = StringUtils.hasText(request.getCheckinMethod())
                ? ValueFormats.requireText(request.getCheckinMethod(), "登记方式", 24) : VisitorCheckin.METHOD_MANUAL;
        if (!CHECKIN_METHODS.contains(checkinMethod)) {
            throw new ServiceException("登记方式不合法（MANUAL/QR/CARD/DEVICE/OTHER）");
        }
        checkin.setCheckinMethod(checkinMethod);
        boolean verified = Boolean.TRUE.equals(request.getIdentityVerified());
        checkin.setIdentityVerified(verified ? 1 : 0);
        checkin.setVerifiedBy(verified ? operator.getOperatorId() : null);
        checkin.setVerifiedAt(verified ? now : null);
        String visitReason = ValueFormats.trimToNull(request.getVisitReason(), 1000, "来访事由");
        if (visitReason == null) {
            visitReason = clamp(appt.getVisitPurpose(), 1000);
        }
        checkin.setVisitReason(visitReason);
        checkin.setActualGuestCount(appt.getVisitorCount() != null && appt.getVisitorCount() > 0
                ? appt.getVisitorCount() : 1);
        LocalDateTime expectedLeaveAt = VisitorDateTimes.parse(request.getExpectedLeaveAt(), "预计离开时间");
        if (expectedLeaveAt == null) {
            expectedLeaveAt = appt.getExpectedLeaveAt();
        }
        if (expectedLeaveAt == null) {
            expectedLeaveAt = now.plusHours(8);
        }
        checkin.setExpectedLeaveAt(expectedLeaveAt);
        checkin.setStatus(VisitorCheckin.STATUS_CHECKED_IN);
        checkin.setReceptionistId(operator.getOperatorId());
        checkin.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
        checkin.setCreatedBy(operator.getOperatorId());
        checkin.setCreatedAt(now);
        checkin.setUpdatedBy(operator.getOperatorId());
        checkin.setUpdatedAt(now);
        checkin.setVersionNo(1);
        checkin.setDelFlag("0");
        try {
            checkinMapper.insert(checkin);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("到访登记编号并发冲突，请刷新后重试");
        }

        if (request.getCompanions() != null) {
            for (VisitorCheckinCompanionInput input : request.getCompanions()) {
                if (input == null) {
                    continue;
                }
                VisitorCheckinCompanion companion = new VisitorCheckinCompanion();
                companion.setCompanyId(companyId);
                companion.setCheckinId(checkin.getId());
                companion.setVisitorId(input.getVisitorId());
                companion.setCompanionName(ValueFormats.requireText(input.getCompanionName(), "同行人姓名", 128));
                companion.setMobile(ValueFormats.trimToNull(input.getMobile(), 64, "同行人电话"));
                companion.setIdentityType(ValueFormats.trimToNull(input.getIdentityType(), 32, "同行人证件类型"));
                companion.setCheckinStatus(VisitorCheckinCompanion.CHECKIN_STATUS_CHECKED_IN);
                companion.setCheckinAt(now);
                companion.setCreatedAt(now);
                companionMapper.insert(companion);
            }
        }

        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("checkinNo", checkin.getCheckinNo());
        snapshot.put("appointmentId", appointmentId);
        snapshot.put("visitorId", visitor.getId());
        snapshot.put("status", VisitorCheckin.STATUS_CHECKED_IN);
        auditSupport.logBusiness(companyId, BIZ_TYPE, checkin.getId(), "CREATE", null, snapshot,
                "登记入访", operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, checkin.getId(), companyId, operator.getOperatorId());
        return checkin.getId();
    }

    private VisitorIdentity resolvePrimaryIdentity(Long companyId, Long visitorId) {
        List<VisitorIdentity> identities = identityMapper.selectList(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getCompanyId, companyId)
                .eq(VisitorIdentity::getVisitorId, visitorId)
                .orderByAsc(VisitorIdentity::getId));
        if (identities == null || identities.isEmpty()) {
            return null;
        }
        for (VisitorIdentity identity : identities) {
            if (Integer.valueOf(1).equals(identity.getIsPrimary())) {
                return identity;
            }
        }
        return identities.get(0);
    }

    // ------------------------------------------------------------ 修改

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(VisitorCheckinUpdateRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long id = ValueFormats.requireId(request.getId(), "到访登记");
        VisitorCheckin current = require(companyId, id);
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(current.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(current.getStatus())) {
            throw new ServiceException("当前到访状态不允许修改");
        }
        requireVersion(request.getVersion(), current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<VisitorCheckin> wrapper = Wrappers.<VisitorCheckin>lambdaUpdate()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, id)
                .eq(VisitorCheckin::getVersionNo, request.getVersion());
        if (request.getHostEmployeeId() != null) {
            wrapper.set(VisitorCheckin::getHostEmployeeId, request.getHostEmployeeId());
        }
        if (request.getHostDeptId() != null) {
            wrapper.set(VisitorCheckin::getHostDeptId, request.getHostDeptId());
        }
        if (request.getVisitLocationId() != null) {
            wrapper.set(VisitorCheckin::getVisitLocationId, request.getVisitLocationId());
        }
        if (request.getEntryGateLocationId() != null) {
            wrapper.set(VisitorCheckin::getEntryGateLocationId, request.getEntryGateLocationId());
        }
        if (request.getVisitReason() != null) {
            wrapper.set(VisitorCheckin::getVisitReason,
                    ValueFormats.trimToNull(request.getVisitReason(), 1000, "来访事由"));
        }
        if (request.getRemark() != null) {
            wrapper.set(VisitorCheckin::getRemark, ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
        }
        if (StringUtils.hasText(request.getExpectedLeaveAt())) {
            LocalDateTime expectedLeaveAt = VisitorDateTimes.parse(request.getExpectedLeaveAt(), "预计离开时间");
            if (expectedLeaveAt == null || !expectedLeaveAt.isAfter(current.getCheckinAt())) {
                throw new ServiceException("预计离开时间必须晚于登记时间");
            }
            wrapper.set(VisitorCheckin::getExpectedLeaveAt, expectedLeaveAt);
        }
        wrapper.set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                .set(VisitorCheckin::getUpdatedAt, now)
                .set(VisitorCheckin::getVersionNo, ValueFormats.nextVersion(request.getVersion()));
        int rows = checkinMapper.update(null, wrapper);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        Map<String, Object> before = new HashMap<>();
        before.put("status", current.getStatus());
        before.put("hostEmployeeId", current.getHostEmployeeId());
        before.put("hostDeptId", current.getHostDeptId());
        before.put("visitLocationId", current.getVisitLocationId());
        before.put("entryGateLocationId", current.getEntryGateLocationId());
        before.put("visitReason", current.getVisitReason());
        before.put("expectedLeaveAt", VisitorDateTimes.format(current.getExpectedLeaveAt()));
        before.put("remark", current.getRemark());
        Map<String, Object> after = new HashMap<>();
        after.put("status", current.getStatus());
        after.put("hostEmployeeId", request.getHostEmployeeId() != null
                ? request.getHostEmployeeId() : current.getHostEmployeeId());
        after.put("hostDeptId", request.getHostDeptId() != null ? request.getHostDeptId() : current.getHostDeptId());
        after.put("visitLocationId", request.getVisitLocationId() != null
                ? request.getVisitLocationId() : current.getVisitLocationId());
        after.put("entryGateLocationId", request.getEntryGateLocationId() != null
                ? request.getEntryGateLocationId() : current.getEntryGateLocationId());
        after.put("visitReason", request.getVisitReason() != null
                ? ValueFormats.trimToNull(request.getVisitReason(), 1000, "来访事由") : current.getVisitReason());
        after.put("expectedLeaveAt", StringUtils.hasText(request.getExpectedLeaveAt())
                ? VisitorDateTimes.format(VisitorDateTimes.parse(request.getExpectedLeaveAt(), "预计离开时间"))
                : VisitorDateTimes.format(current.getExpectedLeaveAt()));
        after.put("remark", request.getRemark() != null
                ? ValueFormats.trimToNull(request.getRemark(), 1000, "备注") : current.getRemark());
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "UPDATE", before, after, "修改入访登记", operator);
    }

    // ------------------------------------------------------------ 动作

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enter(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorCheckin current = require(companyId, id);
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(current.getStatus())) {
            throw new ServiceException("当前到访状态不允许确认入厂");
        }
        requireVersion(version, current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();

        if (current.getAppointmentId() != null) {
            VisitorAppointment appt = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                    .eq(VisitorAppointment::getCompanyId, companyId)
                    .eq(VisitorAppointment::getId, current.getAppointmentId())
                    .last("LIMIT 1"));
            if (appt == null || (!"CONFIRMED".equals(appt.getStatus()) && !"ARRIVED".equals(appt.getStatus()))) {
                throw new ServiceException("来访单状态已变更，不能入厂");
            }
            if ("CONFIRMED".equals(appt.getStatus())) {
                appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                        .eq(VisitorAppointment::getCompanyId, companyId)
                        .eq(VisitorAppointment::getId, appt.getId())
                        .eq(VisitorAppointment::getStatus, "CONFIRMED")
                        .set(VisitorAppointment::getStatus, "ARRIVED")
                        .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                        .set(VisitorAppointment::getUpdatedAt, now));
            }
        }

        int rows = checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, id)
                .eq(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN)
                .eq(VisitorCheckin::getVersionNo, version)
                .set(VisitorCheckin::getStatus, VisitorCheckin.STATUS_IN_SITE)
                .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                .set(VisitorCheckin::getUpdatedAt, now)
                .set(VisitorCheckin::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ_TYPE, id, "BUSINESS", VisitorCheckin.STATUS_CHECKED_IN,
                VisitorCheckin.STATUS_IN_SITE, "ENTER", operator, null);
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE",
                Collections.singletonMap("status", VisitorCheckin.STATUS_CHECKED_IN),
                Collections.singletonMap("status", VisitorCheckin.STATUS_IN_SITE), "确认入厂", operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String text = ValueFormats.requireText(reason, "拒绝原因", 500);
        VisitorCheckin current = require(companyId, id);
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(current.getStatus())) {
            throw new ServiceException("当前到访状态不允许拒绝入厂");
        }
        requireVersion(version, current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        String newRemark = appendRemark(current.getRemark(), " | 拒绝入厂：" + text, 1000);
        int rows = checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, id)
                .eq(VisitorCheckin::getStatus, VisitorCheckin.STATUS_CHECKED_IN)
                .eq(VisitorCheckin::getVersionNo, version)
                .set(VisitorCheckin::getStatus, VisitorCheckin.STATUS_REJECTED)
                .set(VisitorCheckin::getRemark, newRemark)
                .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                .set(VisitorCheckin::getUpdatedAt, now)
                .set(VisitorCheckin::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ_TYPE, id, "BUSINESS", VisitorCheckin.STATUS_CHECKED_IN,
                VisitorCheckin.STATUS_REJECTED, "REJECT", operator, text);
        Map<String, Object> after = new HashMap<>();
        after.put("status", VisitorCheckin.STATUS_REJECTED);
        after.put("remark", newRemark);
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE",
                Collections.singletonMap("status", VisitorCheckin.STATUS_CHECKED_IN), after, text, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void abnormal(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String text = ValueFormats.requireText(reason, "异常原因", 500);
        VisitorCheckin current = require(companyId, id);
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(current.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(current.getStatus())) {
            throw new ServiceException("当前到访状态不允许标记异常");
        }
        requireVersion(version, current.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        String fromStatus = current.getStatus();
        String newRemark = appendRemark(current.getRemark(), " | 标记异常：" + text, 1000);
        int rows = checkinMapper.update(null, Wrappers.<VisitorCheckin>lambdaUpdate()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, id)
                .in(VisitorCheckin::getStatus,
                        Arrays.asList(VisitorCheckin.STATUS_CHECKED_IN, VisitorCheckin.STATUS_IN_SITE))
                .eq(VisitorCheckin::getVersionNo, version)
                .set(VisitorCheckin::getStatus, VisitorCheckin.STATUS_ABNORMAL)
                .set(VisitorCheckin::getRemark, newRemark)
                .set(VisitorCheckin::getUpdatedBy, operator.getOperatorId())
                .set(VisitorCheckin::getUpdatedAt, now)
                .set(VisitorCheckin::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ_TYPE, id, "BUSINESS", fromStatus,
                VisitorCheckin.STATUS_ABNORMAL, "ABNORMAL", operator, text);
        Map<String, Object> after = new HashMap<>();
        after.put("status", VisitorCheckin.STATUS_ABNORMAL);
        after.put("remark", newRemark);
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE",
                Collections.singletonMap("status", fromStatus), after, text, operator);
    }

    // ------------------------------------------------------------ 内部

    private VisitorCheckin require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或到访登记ID");
        }
        VisitorCheckin current = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, id)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("到访登记不存在");
        }
        return current;
    }

    private static void requireVersion(Integer version, Integer current) {
        if (version == null || !version.equals(current)) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
    }

    private VisitorCheckinVO toVO(VisitorCheckin c) {
        VisitorCheckinVO vo = new VisitorCheckinVO();
        vo.setId(ValueFormats.id(c.getId()));
        vo.setCompanyId(ValueFormats.id(c.getCompanyId()));
        vo.setCheckinNo(c.getCheckinNo());
        vo.setAppointmentId(ValueFormats.id(c.getAppointmentId()));
        vo.setAppointmentGuestId(ValueFormats.id(c.getAppointmentGuestId()));
        vo.setVisitorId(ValueFormats.id(c.getVisitorId()));
        vo.setVisitorName(c.getVisitorName());
        vo.setVisitorMobile(c.getVisitorMobile());
        vo.setOrganizationName(c.getOrganizationName());
        vo.setIdentityType(c.getIdentityType());
        vo.setHostEmployeeId(ValueFormats.id(c.getHostEmployeeId()));
        vo.setHostDeptId(ValueFormats.id(c.getHostDeptId()));
        vo.setVisitLocationId(ValueFormats.id(c.getVisitLocationId()));
        vo.setEntryGateLocationId(ValueFormats.id(c.getEntryGateLocationId()));
        vo.setCheckinAt(ValueFormats.dateTime(c.getCheckinAt()));
        vo.setCheckinMethod(c.getCheckinMethod());
        vo.setIdentityVerified(Integer.valueOf(1).equals(c.getIdentityVerified()));
        vo.setVerifiedBy(ValueFormats.id(c.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(c.getVerifiedAt()));
        vo.setVisitReason(c.getVisitReason());
        vo.setActualGuestCount(c.getActualGuestCount());
        vo.setExpectedLeaveAt(ValueFormats.dateTime(c.getExpectedLeaveAt()));
        vo.setStatus(c.getStatus());
        vo.setReceptionistId(ValueFormats.id(c.getReceptionistId()));
        vo.setRemark(c.getRemark());
        vo.setCreatedBy(ValueFormats.id(c.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(c.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(c.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(c.getUpdatedAt()));
        vo.setVersion(c.getVersionNo());
        return vo;
    }

    private VisitorCheckinCompanionVO toCompanionVO(VisitorCheckinCompanion c) {
        VisitorCheckinCompanionVO vo = new VisitorCheckinCompanionVO();
        vo.setId(ValueFormats.id(c.getId()));
        vo.setCheckinId(ValueFormats.id(c.getCheckinId()));
        vo.setVisitorId(ValueFormats.id(c.getVisitorId()));
        vo.setCompanionName(c.getCompanionName());
        vo.setMobile(c.getMobile());
        vo.setIdentityType(c.getIdentityType());
        vo.setCheckinStatus(c.getCheckinStatus());
        vo.setCheckinAt(ValueFormats.dateTime(c.getCheckinAt()));
        vo.setCheckoutAt(ValueFormats.dateTime(c.getCheckoutAt()));
        return vo;
    }

    private static String appendRemark(String existing, String suffix, int maxLength) {
        String merged = (existing == null ? "" : existing) + suffix;
        if (merged.length() > maxLength) {
            merged = merged.substring(0, maxLength);
        }
        return merged;
    }

    private static String clamp(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static boolean isDateOnly(String value) {
        return value != null && value.trim().length() <= 10;
    }

    private static boolean hasText(String value) {
        return StringUtils.hasText(value);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
