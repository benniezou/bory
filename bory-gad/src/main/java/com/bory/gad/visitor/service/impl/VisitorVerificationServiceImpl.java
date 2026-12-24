package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.domain.VisitorAppointmentGuest;
import com.bory.gad.visitor.domain.VisitorDataAccessLog;
import com.bory.gad.visitor.domain.VisitorIdentity;
import com.bory.gad.visitor.dto.VisitorVerificationMatchRequest;
import com.bory.gad.visitor.dto.VisitorVerificationQuery;
import com.bory.gad.visitor.dto.VisitorVerificationRequest;
import com.bory.gad.visitor.mapper.VisitorAppointmentGuestMapper;
import com.bory.gad.visitor.mapper.VisitorAppointmentMapper;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorIdentityMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.service.VisitorVerificationService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorVerificationGuestVO;
import com.bory.gad.visitor.vo.VisitorVerificationMatchVO;
import com.bory.gad.visitor.vo.VisitorVerificationResultVO;
import com.bory.gad.visitor.vo.VisitorVerificationVO;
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
 * 05.5 身份核验：已确认来访单列表 / 证件匹配 / 现场核验建档。
 */
@Service
public class VisitorVerificationServiceImpl implements VisitorVerificationService {

    private static final int PAGE_MAX_SIZE = 200;

    private static final String BIZ_VERIFY = "VISITOR_VERIFY_CREATE";

    private static final String STATUS_CONFIRMED = "CONFIRMED";

    private static final Set<String> CATEGORIES = new HashSet<>(Arrays.asList(
            "CUSTOMER", "SUPPLIER", "PARTNER", "GOVERNMENT", "OTHER"));

    private final VisitorAppointmentMapper appointmentMapper;

    private final VisitorAppointmentGuestMapper appointmentGuestMapper;

    private final VisitorIdentityMapper identityMapper;

    private final VisitorMapper visitorMapper;

    private final VisitorCheckinMapper visitorCheckinMapper;

    private final VisitorIdentityCrypto identityCrypto;

    private final VisitorAuditSupport auditSupport;

    private final BusinessNumberGenerator numberGenerator;


    private final IdempotencyGuard idempotencyGuard;

    public VisitorVerificationServiceImpl(VisitorAppointmentMapper appointmentMapper,
                                          VisitorAppointmentGuestMapper appointmentGuestMapper,
                                          VisitorIdentityMapper identityMapper,
                                          VisitorMapper visitorMapper,
                                          VisitorCheckinMapper visitorCheckinMapper,
                                          VisitorIdentityCrypto identityCrypto,
                                          VisitorAuditSupport auditSupport,
                                          BusinessNumberGenerator numberGenerator,
                                          IdempotencyGuard idempotencyGuard) {
        this.appointmentMapper = appointmentMapper;
        this.appointmentGuestMapper = appointmentGuestMapper;
        this.identityMapper = identityMapper;
        this.visitorMapper = visitorMapper;
        this.visitorCheckinMapper = visitorCheckinMapper;
        this.identityCrypto = identityCrypto;
        this.auditSupport = auditSupport;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 待核验来访单列表

    @Override
    public IPage<VisitorVerificationVO> page(VisitorVerificationQuery query) {
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();

        LambdaQueryWrapper<VisitorAppointment> wrapper = Wrappers.<VisitorAppointment>lambdaQuery()
                .eq(VisitorAppointment::getStatus, STATUS_CONFIRMED);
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
        LocalDateTime dateFrom = VisitorDateTimes.parse(query.getDateFrom(), "开始日期");
        LocalDateTime dateTo = VisitorDateTimes.parse(query.getDateTo(), "结束日期");
        if (dateFrom != null) {
            wrapper.ge(VisitorAppointment::getExpectedArrivalAt, dateFrom);
        }
        if (dateTo != null) {
            if (isDateOnly(query.getDateTo())) {
                wrapper.lt(VisitorAppointment::getExpectedArrivalAt, dateTo.plusDays(1));
            } else {
                wrapper.le(VisitorAppointment::getExpectedArrivalAt, dateTo);
            }
        }
        wrapper.orderByAsc(VisitorAppointment::getExpectedArrivalAt).orderByAsc(VisitorAppointment::getId);

        IPage<VisitorAppointment> source = appointmentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<VisitorAppointment> rows = source.getRecords();
        Map<Long, List<VisitorVerificationGuestVO>> guestMap = loadGuests(rows);
        List<VisitorVerificationVO> records = new ArrayList<>();
        for (VisitorAppointment appointment : rows) {
            VisitorVerificationVO vo = toVO(appointment,
                    guestMap.getOrDefault(appointment.getId(), Collections.emptyList()));
            records.add(vo);
        }
        Page<VisitorVerificationVO> out = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        out.setRecords(records);
        return out;
    }

    private Set<Long> findGuestAppointmentIds(String keyword) {
        List<Long> visitorIds = visitorMapper.selectList(Wrappers.<Visitor>lambdaQuery()
                        .select(Visitor::getId)
                        .like(Visitor::getVisitorName, keyword))
                .stream().map(Visitor::getId).filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        if (visitorIds.isEmpty()) {
            return Collections.emptySet();
        }
        List<VisitorAppointmentGuest> guestRows = appointmentGuestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .select(VisitorAppointmentGuest::getAppointmentId)
                        .in(VisitorAppointmentGuest::getVisitorId, visitorIds));
        Set<Long> ids = new HashSet<>();
        for (VisitorAppointmentGuest guest : guestRows) {
            if (guest.getAppointmentId() != null) {
                ids.add(guest.getAppointmentId());
            }
        }
        return ids;
    }

    private Map<Long, List<VisitorVerificationGuestVO>> loadGuests(List<VisitorAppointment> rows) {
        Map<Long, List<VisitorVerificationGuestVO>> grouped = new HashMap<>();
        if (rows == null || rows.isEmpty()) {
            return grouped;
        }
        List<Long> ids = new ArrayList<>();
        for (VisitorAppointment row : rows) {
            ids.add(row.getId());
        }
        List<VisitorAppointmentGuest> guests = appointmentGuestMapper.selectList(
                Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                        .in(VisitorAppointmentGuest::getAppointmentId, ids)
                        .orderByAsc(VisitorAppointmentGuest::getAppointmentId)
                        .orderByAsc(VisitorAppointmentGuest::getId));
        Set<Long> visitorIds = guests.stream().map(VisitorAppointmentGuest::getVisitorId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Long, Visitor> visitors = new HashMap<>();
        if (!visitorIds.isEmpty()) {
            for (Visitor visitor : visitorMapper.selectList(
                    Wrappers.<Visitor>lambdaQuery().in(Visitor::getId, visitorIds))) {
                visitors.put(visitor.getId(), visitor);
            }
        }
        for (VisitorAppointmentGuest guest : guests) {
            grouped.computeIfAbsent(guest.getAppointmentId(), k -> new ArrayList<>())
                    .add(toGuestVO(guest, visitors.get(guest.getVisitorId())));
        }
        return grouped;
    }

    private VisitorVerificationVO toVO(VisitorAppointment appointment, List<VisitorVerificationGuestVO> guests) {
        VisitorVerificationVO vo = new VisitorVerificationVO();
        vo.setId(ValueFormats.id(appointment.getId()));
        vo.setAppointmentNo(appointment.getAppointmentNo());
        vo.setSourceType(appointment.getSourceType());
        vo.setVisitSubject(appointment.getVisitSubject());
        VisitorVerificationGuestVO primary = resolvePrimaryGuest(guests);
        if (primary != null) {
            vo.setVisitorId(primary.getVisitorId());
            vo.setVisitorName(primary.getGuestName());
            vo.setVisitorOrgName(primary.getOrganizationName());
        }
        vo.setVisitorCount(guests == null ? 0 : guests.size());
        vo.setHostEmployeeId(ValueFormats.id(appointment.getHostEmployeeId()));
        vo.setHostDeptId(ValueFormats.id(appointment.getHostDeptId()));
        vo.setExpectedArrivalAt(ValueFormats.dateTime(appointment.getExpectedArrivalAt()));
        vo.setExpectedLeaveAt(ValueFormats.dateTime(appointment.getExpectedLeaveAt()));
        vo.setStatus(appointment.getStatus());
        vo.setGuests(guests);
        return vo;
    }

    private static VisitorVerificationGuestVO resolvePrimaryGuest(List<VisitorVerificationGuestVO> guests) {
        if (guests == null || guests.isEmpty()) {
            return null;
        }
        for (VisitorVerificationGuestVO guest : guests) {
            if (Boolean.TRUE.equals(guest.getIsPrimaryContact())) {
                return guest;
            }
        }
        return guests.get(0);
    }

    private VisitorVerificationGuestVO toGuestVO(VisitorAppointmentGuest guest, Visitor visitor) {
        VisitorVerificationGuestVO vo = new VisitorVerificationGuestVO();
        vo.setId(ValueFormats.id(guest.getId()));
        vo.setAppointmentId(ValueFormats.id(guest.getAppointmentId()));
        vo.setVisitorId(ValueFormats.id(guest.getVisitorId()));
        vo.setGuestSequence(guest.getGuestSequence());
        vo.setIsPrimaryContact(Integer.valueOf(1).equals(guest.getIsPrimaryContact()));
        vo.setCheckStatus(guest.getCheckStatus());
        if (visitor != null) {
            vo.setGuestName(visitor.getVisitorName());
            vo.setMobileMasked(maskMobileFromEnc(visitor.getMobileEnc()));
            vo.setOrganizationName(visitor.getUnitName());
        }
        return vo;
    }

    // ------------------------------------------------------------ 证件匹配

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VisitorVerificationMatchVO match(VisitorVerificationMatchRequest request) {
        OperatorContext operator = OperatorContext.current();
        String docType = ValueFormats.requireText(request.getDocType(), "证件类型", 32);
        String docNo = ValueFormats.requireText(request.getDocNo(), "证件号", 64);
        String docHash = identityCrypto.hashDoc(docType, docNo);

        VisitorIdentity identity = identityMapper.selectOne(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getDocType, docType)
                .eq(VisitorIdentity::getDocNoHash, docHash)
                .orderByAsc(VisitorIdentity::getId)
                .last("LIMIT 1"));
        if (identity == null) {
            return notMatched();
        }
        Visitor visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getId, identity.getVisitorId())
                .last("LIMIT 1"));
        if (visitor == null) {
            return notMatched();
        }
        String mobileHash = visitor.getMobileHash();
        if ("MERGED".equals(visitor.getVisitorStatus()) && visitor.getMergedIntoId() != null) {
            Visitor target = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                    .eq(Visitor::getId, visitor.getMergedIntoId())
                    .last("LIMIT 1"));
            if (target == null || !"ACTIVE".equals(target.getVisitorStatus())) {
                return notMatched();
            }
            if (target.getMobileHash() != null) {
                mobileHash = target.getMobileHash();
            }
            visitor = target;
        }
        boolean restricted = visitorCheckinMapper.countActiveDenyRestriction( visitor.getId(),
                identity.getDocNoHash(), mobileHash) > 0;

        VisitorVerificationMatchVO vo = new VisitorVerificationMatchVO();
        vo.setMatched(Boolean.TRUE);
        vo.setVisitorId(ValueFormats.id(visitor.getId()));
        vo.setVisitorCode(visitor.getVisitorCode());
        vo.setVisitorName(visitor.getVisitorName());
        vo.setUnitName(visitor.getUnitName());
        vo.setVisitorCategory(visitor.getVisitorCategory());
        vo.setVisitorStatus(visitor.getVisitorStatus());
        vo.setMaskedDocNo(identityCrypto.maskDoc(docNo));
        vo.setMaskedMobile(hasText(visitor.getMobileEnc())
                ? identityCrypto.maskMobile(identityCrypto.decryptSecret(visitor.getMobileEnc())) : null);
        vo.setRestricted(restricted);

        auditSupport.logDataAccess( visitor.getId(), VisitorDataAccessLog.DATA_PROFILE,
                VisitorDataAccessLog.ACTION_VIEW, "身份核验匹配", operator);
        return vo;
    }

    private static VisitorVerificationMatchVO notMatched() {
        VisitorVerificationMatchVO vo = new VisitorVerificationMatchVO();
        vo.setMatched(Boolean.FALSE);
        vo.setRestricted(Boolean.FALSE);
        return vo;
    }

    // ------------------------------------------------------------ 现场核验建档

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VisitorVerificationResultVO verify(VisitorVerificationRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();

        String key = idempotencyGuard.requireKey(idempotencyKey);
        String docType = ValueFormats.requireText(request.getDocType(), "证件类型", 32);
        String docNo = ValueFormats.requireText(request.getDocNo(), "证件号", 64);
        String visitorName = ValueFormats.requireText(request.getVisitorName(), "访客姓名", 128);
        String visitorCategory = ValueFormats.trimToNull(request.getVisitorCategory(), 24, "访客分类");
        if (visitorCategory == null) {
            visitorCategory = "OTHER";
        } else if (!CATEGORIES.contains(visitorCategory)) {
            throw new ServiceException("访客分类不合法（CUSTOMER/SUPPLIER/PARTNER/GOVERNMENT/OTHER）");
        }
        String mobile = ValueFormats.trimToNull(request.getMobile(), 32, "手机号");
        String unitName = ValueFormats.trimToNull(request.getUnitName(), 255, "所属单位");
        String verifyChannel = ValueFormats.trimToNull(request.getVerifyChannel(), 32, "核验渠道");
        if (verifyChannel == null) {
            verifyChannel = "MANUAL";
        }
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        String normalizedDocNo = identityCrypto.normalizeDocNo(docNo);
        String docHash = identityCrypto.hashDoc(docType, docNo);

        List<String> fpParts = Arrays.asList(
                 docType, normalizedDocNo, visitorName,
                String.valueOf(request.getAppointmentId()), String.valueOf(request.getAppointmentGuestId()));
        String fingerprint = RequestFingerprint.of(fpParts);
        Long replay = idempotencyGuard.findReplayResult(BIZ_VERIFY, key, fingerprint);
        if (replay != null) {
            Visitor existing = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                    .eq(Visitor::getId, replay)
                    .last("LIMIT 1"));
            if (existing == null) {
                VisitorVerificationResultVO vo = new VisitorVerificationResultVO();
                vo.setVisitorId(ValueFormats.id(replay));
                vo.setMaskedDocNo(identityCrypto.maskDoc(normalizedDocNo));
                vo.setCreated(Boolean.FALSE);
                return vo;
            }
            return buildResult(existing, normalizedDocNo, false, maskMobileFromEnc(existing.getMobileEnc()));
        }

        LocalDateTime now = LocalDateTime.now();
        VisitorIdentity identity = identityMapper.selectOne(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getDocType, docType)
                .eq(VisitorIdentity::getDocNoHash, docHash)
                .orderByAsc(VisitorIdentity::getId)
                .last("LIMIT 1"));
        Visitor visitor;
        String effectiveMobileEnc;
        boolean created;
        if (identity != null) {
            visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                    .eq(Visitor::getId, identity.getVisitorId())
                    .last("LIMIT 1"));
            if (visitor == null) {
                throw new ServiceException("访客档案不存在");
            }
            Long attachVisitorId = null;
            if ("MERGED".equals(visitor.getVisitorStatus()) && visitor.getMergedIntoId() != null) {
                Visitor target = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                        .eq(Visitor::getId, visitor.getMergedIntoId())
                        .last("LIMIT 1"));
                if (target != null && "ACTIVE".equals(target.getVisitorStatus())) {
                    visitor = target;
                    attachVisitorId = target.getId();
                }
            }
            updateIdentityForVerify( identity, attachVisitorId, docType, normalizedDocNo,
                    verifyChannel, now, operator);

            effectiveMobileEnc = visitor.getMobileEnc();
            boolean visitorChanged = false;
            LambdaUpdateWrapper<Visitor> vw = Wrappers.<Visitor>lambdaUpdate()
                    .eq(Visitor::getId, visitor.getId())
                    .eq(Visitor::getVersionNo, visitor.getVersionNo());
            if (mobile != null && !hasText(visitor.getMobileEnc())) {
                effectiveMobileEnc = identityCrypto.encryptSecret(mobile);
                vw.set(Visitor::getMobileEnc, effectiveMobileEnc);
                vw.set(Visitor::getMobileHash, identityCrypto.hashMobile(mobile));
                visitorChanged = true;
            }
            if (unitName != null && !hasText(visitor.getUnitName())) {
                vw.set(Visitor::getUnitName, unitName);
                visitorChanged = true;
            }
            if (visitorChanged) {
                vw.set(Visitor::getUpdatedBy, operator.getOperatorId())
                        .set(Visitor::getUpdatedAt, now)
                        .set(Visitor::getVersionNo, ValueFormats.nextVersion(visitor.getVersionNo()));
                int rows = visitorMapper.update(null, vw);
                if (rows == 0) {
                    throw new ServiceException("访客档案已被他人修改，请刷新后重试");
                }
            }
            created = false;
            Map<String, Object> snapshot = new HashMap<>();
            snapshot.put("visitorCode", visitor.getVisitorCode());
            snapshot.put("verifyChannel", verifyChannel);
            logVisitorBusiness( visitor.getId(), "UPDATE", snapshot, "现场核验更新", operator);
        } else {
            Visitor fresh = new Visitor();
            fresh.setVisitorCode(numberGenerator.next("GAD_VISITOR", null));
            fresh.setVisitorName(visitorName);
            fresh.setUnitName(unitName);
            fresh.setVisitorCategory(visitorCategory);
            if (mobile != null) {
                fresh.setMobileEnc(identityCrypto.encryptSecret(mobile));
                fresh.setMobileHash(identityCrypto.hashMobile(mobile));
            }
            fresh.setVisitorStatus("ACTIVE");
            fresh.setSource("VERIFIED_ON_SITE");
            fresh.setFirstVerifiedAt(now);
            fresh.setCreatedBy(operator.getOperatorId());
            fresh.setCreatedAt(now);
            fresh.setUpdatedBy(operator.getOperatorId());
            fresh.setUpdatedAt(now);
            fresh.setVersionNo(1);
            fresh.setDelFlag("0");
            try {
                visitorMapper.insert(fresh);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("访客编码并发冲突，请刷新后重试");
            }
            VisitorIdentity freshIdentity = new VisitorIdentity();
            freshIdentity.setVisitorId(fresh.getId());
            freshIdentity.setDocType(docType);
            freshIdentity.setDocNoEnc(identityCrypto.encryptSecret(normalizedDocNo));
            freshIdentity.setDocNoHash(docHash);
            freshIdentity.setSaltVer(1);
            freshIdentity.setVerifyStatus("VERIFIED");
            freshIdentity.setVerifyAt(now);
            freshIdentity.setVerifyChannel(verifyChannel);
            freshIdentity.setVerifiedBy(operator.getOperatorId());
            freshIdentity.setIsPrimary(1);
            freshIdentity.setRemark(remark);
            freshIdentity.setCreatedBy(operator.getOperatorId());
            freshIdentity.setCreatedAt(now);
            freshIdentity.setUpdatedBy(operator.getOperatorId());
            freshIdentity.setUpdatedAt(now);
            freshIdentity.setVersionNo(1);
            freshIdentity.setDelFlag("0");
            try {
                identityMapper.insert(freshIdentity);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("该证件正在被并发建档，请重试");
            }
            visitor = fresh;
            effectiveMobileEnc = fresh.getMobileEnc();
            created = true;
            Map<String, Object> snapshot = new HashMap<>();
            snapshot.put("visitorCode", fresh.getVisitorCode());
            snapshot.put("source", "VERIFIED_ON_SITE");
            logVisitorBusiness( fresh.getId(), "CREATE", snapshot, "现场核验建档", operator);
        }

        // 关联来访单与来访人员明细
        if (request.getAppointmentId() != null) {
            VisitorAppointment appt = appointmentMapper.selectOne(Wrappers.<VisitorAppointment>lambdaQuery()
                    .eq(VisitorAppointment::getId, request.getAppointmentId())
                    .last("LIMIT 1"));
            if (appt == null) {
                throw new ServiceException("来访单不存在");
            }
            if (request.getAppointmentGuestId() != null) {
                VisitorAppointmentGuest guest = appointmentGuestMapper.selectOne(
                        Wrappers.<VisitorAppointmentGuest>lambdaQuery()
                                .eq(VisitorAppointmentGuest::getId, request.getAppointmentGuestId())
                                .eq(VisitorAppointmentGuest::getAppointmentId, request.getAppointmentId())
                                .last("LIMIT 1"));
                if (guest == null) {
                    throw new ServiceException("来访人员明细不存在");
                }
                appointmentGuestMapper.update(null, Wrappers.<VisitorAppointmentGuest>lambdaUpdate()
                        .eq(VisitorAppointmentGuest::getId, guest.getId())
                        .set(VisitorAppointmentGuest::getVisitorId, visitor.getId())
                        .set(VisitorAppointmentGuest::getUpdatedAt, now));
            }
            appointmentMapper.update(null, Wrappers.<VisitorAppointment>lambdaUpdate()
                    .eq(VisitorAppointment::getId, appt.getId())
                    .set(VisitorAppointment::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorAppointment::getUpdatedAt, now));
        }

        idempotencyGuard.record(BIZ_VERIFY, key, fingerprint, visitor.getId(), operator.getOperatorId());
        return buildResult(visitor, normalizedDocNo, created, maskMobileFromEnc(effectiveMobileEnc));
    }

    /**
     * 更新证件行核验态；当需要改挂到合并后的目标档案且目标已有相同摘要时报重复键，
     * 此时保留原档案归属并继续（返回 false）。
     */
    private void updateIdentityForVerify( VisitorIdentity identity, Long attachVisitorId,
                                         String docType, String normalizedDocNo, String verifyChannel,
                                         LocalDateTime now, OperatorContext operator) {
        boolean needAttach = attachVisitorId != null && !attachVisitorId.equals(identity.getVisitorId());
        LambdaUpdateWrapper<VisitorIdentity> wrapper = Wrappers.<VisitorIdentity>lambdaUpdate()
                .eq(VisitorIdentity::getId, identity.getId())
                .eq(VisitorIdentity::getVersionNo, identity.getVersionNo())
                .set(VisitorIdentity::getVerifyStatus, "VERIFIED")
                .set(VisitorIdentity::getVerifyAt, now)
                .set(VisitorIdentity::getVerifyChannel, verifyChannel)
                .set(VisitorIdentity::getVerifiedBy, operator.getOperatorId())
                .set(VisitorIdentity::getClearedAt, null)
                .set(VisitorIdentity::getClearDueAt, null)
                .set(VisitorIdentity::getUpdatedBy, operator.getOperatorId())
                .set(VisitorIdentity::getUpdatedAt, now)
                .set(VisitorIdentity::getVersionNo, ValueFormats.nextVersion(identity.getVersionNo()));
        if (!hasText(identity.getDocNoEnc())) {
            wrapper.set(VisitorIdentity::getDocNoEnc, identityCrypto.encryptSecret(normalizedDocNo));
        }
        if (needAttach) {
            wrapper.set(VisitorIdentity::getVisitorId, attachVisitorId);
        }
        try {
            int rows = identityMapper.update(null, wrapper);
            if (rows == 0) {
                throw new ServiceException("证件信息已被他人修改，请刷新后重试");
            }
        } catch (DuplicateKeyException ex) {
            if (!needAttach) {
                throw ex;
            }
            LambdaUpdateWrapper<VisitorIdentity> retry = Wrappers.<VisitorIdentity>lambdaUpdate()
                    .eq(VisitorIdentity::getId, identity.getId())
                    .eq(VisitorIdentity::getVersionNo, identity.getVersionNo())
                    .set(VisitorIdentity::getVerifyStatus, "VERIFIED")
                    .set(VisitorIdentity::getVerifyAt, now)
                    .set(VisitorIdentity::getVerifyChannel, verifyChannel)
                    .set(VisitorIdentity::getVerifiedBy, operator.getOperatorId())
                    .set(VisitorIdentity::getClearedAt, null)
                    .set(VisitorIdentity::getClearDueAt, null)
                    .set(VisitorIdentity::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorIdentity::getUpdatedAt, now)
                    .set(VisitorIdentity::getVersionNo, ValueFormats.nextVersion(identity.getVersionNo()));
            if (!hasText(identity.getDocNoEnc())) {
                retry.set(VisitorIdentity::getDocNoEnc, identityCrypto.encryptSecret(normalizedDocNo));
            }
            int rows = identityMapper.update(null, retry);
            if (rows == 0) {
                throw new ServiceException("证件信息已被他人修改，请刷新后重试");
            }
        }
    }

    private VisitorVerificationResultVO buildResult(Visitor visitor, String normalizedDocNo,
                                                    boolean created, String maskedMobile) {
        VisitorVerificationResultVO vo = new VisitorVerificationResultVO();
        vo.setVisitorId(ValueFormats.id(visitor.getId()));
        vo.setVisitorCode(visitor.getVisitorCode());
        vo.setVisitorName(visitor.getVisitorName());
        vo.setUnitName(visitor.getUnitName());
        vo.setVisitorCategory(visitor.getVisitorCategory());
        vo.setMaskedDocNo(identityCrypto.maskDoc(normalizedDocNo));
        vo.setMaskedMobile(maskedMobile);
        vo.setCreated(created);
        return vo;
    }

    private String maskMobileFromEnc(String mobileEnc) {
        return hasText(mobileEnc) ? identityCrypto.maskMobile(identityCrypto.decryptSecret(mobileEnc)) : null;
    }

    private void logVisitorBusiness( Long visitorId, String changeType,
                                    Map<String, Object> snapshot, String reason, OperatorContext operator) {
        auditSupport.logBusiness( "VISITOR", visitorId, changeType, null, snapshot, reason, operator);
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
}
