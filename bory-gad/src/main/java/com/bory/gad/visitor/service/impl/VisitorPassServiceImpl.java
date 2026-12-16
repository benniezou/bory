package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import com.bory.gad.visitor.domain.VisitorCheckin;
import com.bory.gad.visitor.domain.VisitorPass;
import com.bory.gad.visitor.domain.VisitorPassHistory;
import com.bory.gad.visitor.domain.VisitorPassLocation;
import com.bory.gad.visitor.dto.VisitorPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorPassLocationInput;
import com.bory.gad.visitor.dto.VisitorPassQuery;
import com.bory.gad.visitor.mapper.VisitorCheckinMapper;
import com.bory.gad.visitor.mapper.VisitorPassHistoryMapper;
import com.bory.gad.visitor.mapper.VisitorPassLocationMapper;
import com.bory.gad.visitor.mapper.VisitorPassMapper;
import com.bory.gad.visitor.service.VisitorPassService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorPassCredentialVO;
import com.bory.gad.visitor.vo.VisitorPassHistoryVO;
import com.bory.gad.visitor.vo.VisitorPassLocationVO;
import com.bory.gad.visitor.vo.VisitorPassVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 05.7 通行证：发放 / 归还 / 撤销 / 延期 / 挂失 / 凭证签发与变更留痕。
 */
@Service
public class VisitorPassServiceImpl implements VisitorPassService {

    private static final int PAGE_MAX_SIZE = 200;

    private static final String BIZ_TYPE = "VISITOR_PASS";

    private static final String BIZ_CREATE = VisitorPass.NUMBER_BUSINESS_TYPE;

    private static final Duration MAX_VALIDITY = Duration.ofHours(12);

    private static final Set<String> PASS_TYPES = new HashSet<>(Arrays.asList(
            VisitorPass.TYPE_TEMPORARY, VisitorPass.TYPE_VIP, VisitorPass.TYPE_VEHICLE,
            VisitorPass.TYPE_CONTRACTOR, VisitorPass.TYPE_OTHER));

    private final VisitorPassMapper passMapper;

    private final VisitorPassLocationMapper locationMapper;

    private final VisitorPassHistoryMapper historyMapper;

    private final VisitorCheckinMapper checkinMapper;

    private final VisitorIdentityCrypto identityCrypto;

    private final VisitorAuditSupport auditSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    public VisitorPassServiceImpl(VisitorPassMapper passMapper,
                                  VisitorPassLocationMapper locationMapper,
                                  VisitorPassHistoryMapper historyMapper,
                                  VisitorCheckinMapper checkinMapper,
                                  VisitorIdentityCrypto identityCrypto,
                                  VisitorAuditSupport auditSupport,
                                  BusinessNumberGenerator numberGenerator,
                                  CompanyScopeResolver companyScopeResolver,
                                  IdempotencyGuard idempotencyGuard) {
        this.passMapper = passMapper;
        this.locationMapper = locationMapper;
        this.historyMapper = historyMapper;
        this.checkinMapper = checkinMapper;
        this.identityCrypto = identityCrypto;
        this.auditSupport = auditSupport;
        this.numberGenerator = numberGenerator;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VisitorPassVO> page(VisitorPassQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();

        LambdaQueryWrapper<VisitorPass> wrapper = Wrappers.<VisitorPass>lambdaQuery()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getPassStatus()), VisitorPass::getPassStatus, trim(query.getPassStatus()))
                .eq(StringUtils.hasText(query.getPassType()), VisitorPass::getPassType, trim(query.getPassType()))
                .eq(query.getCheckinId() != null, VisitorPass::getCheckinId, query.getCheckinId())
                .eq(query.getVisitorId() != null, VisitorPass::getVisitorId, query.getVisitorId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorPass::getPassNo, keyword)
                    .or().like(VisitorPass::getPassCardNo, keyword));
        }
        wrapper.orderByDesc(VisitorPass::getIssueAt).orderByDesc(VisitorPass::getId);
        IPage<VisitorPass> source = passMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(this::toVO);
    }

    @Override
    public VisitorPassVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorPass pass = require(companyId, id);
        VisitorPassVO vo = toVO(pass);
        List<VisitorPassLocation> locations = locationMapper.selectList(
                Wrappers.<VisitorPassLocation>lambdaQuery()
                        .eq(VisitorPassLocation::getCompanyId, companyId)
                        .eq(VisitorPassLocation::getPassId, pass.getId())
                        .orderByAsc(VisitorPassLocation::getId));
        List<VisitorPassLocationVO> locationVOs = new ArrayList<>();
        for (VisitorPassLocation location : locations) {
            locationVOs.add(toLocationVO(location));
        }
        vo.setLocations(locationVOs);
        List<VisitorPassHistory> histories = historyMapper.selectList(
                Wrappers.<VisitorPassHistory>lambdaQuery()
                        .eq(VisitorPassHistory::getCompanyId, companyId)
                        .eq(VisitorPassHistory::getPassId, pass.getId())
                        .orderByDesc(VisitorPassHistory::getOperatedAt)
                        .orderByDesc(VisitorPassHistory::getId));
        List<VisitorPassHistoryVO> historyVOs = new ArrayList<>();
        for (VisitorPassHistory history : histories) {
            historyVOs.add(toHistoryVO(history));
        }
        vo.setHistory(historyVOs);
        return vo;
    }

    @Override
    public VisitorPassCredentialVO credential(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        VisitorPass pass = require(companyId, id);
        LocalDateTime now = LocalDateTime.now();
        if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())
                || pass.getValidTo() == null || !pass.getValidTo().isAfter(now)) {
            throw new ServiceException("通行证已失效");
        }
        List<VisitorPassLocation> locations = locationMapper.selectList(
                Wrappers.<VisitorPassLocation>lambdaQuery()
                        .eq(VisitorPassLocation::getCompanyId, companyId)
                        .eq(VisitorPassLocation::getPassId, pass.getId()));
        TreeSet<Long> allowed = new TreeSet<>();
        for (VisitorPassLocation location : locations) {
            if (VisitorPassLocation.ACCESS_ALLOW.equals(location.getAccessType())
                    && location.getLocationId() != null) {
                allowed.add(location.getLocationId());
            }
        }
        List<String> locationIds = new ArrayList<>();
        for (Long locationId : allowed) {
            locationIds.add(String.valueOf(locationId));
        }
        ZoneId zone = ZoneId.systemDefault();
        String payload = pass.getPassNo() + "|" + pass.getCheckinId() + "|"
                + pass.getValidFrom().atZone(zone).toEpochSecond() + "|"
                + pass.getValidTo().atZone(zone).toEpochSecond() + "|"
                + String.join(",", locationIds);
        VisitorPassCredentialVO vo = new VisitorPassCredentialVO();
        vo.setPassNo(pass.getPassNo());
        vo.setCheckinId(ValueFormats.id(pass.getCheckinId()));
        vo.setValidFrom(ValueFormats.dateTime(pass.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(pass.getValidTo()));
        vo.setLocationIds(locationIds);
        vo.setPayload(payload);
        vo.setSignature(identityCrypto.signPassPayload(payload));
        return vo;
    }

    // ------------------------------------------------------------ 发放

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorPassIssueRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);

        String key = idempotencyGuard.requireKey(idempotencyKey);
        Long checkinId = ValueFormats.requireId(request.getCheckinId(), "到访登记");
        String passCardNo = ValueFormats.requireText(request.getPassCardNo(), "通行证卡号", 64);
        String validFromRaw = request.getValidFrom();
        String validToRaw = request.getValidTo();
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                str(companyId), str(checkinId), passCardNo, str(validFromRaw), str(validToRaw)));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, checkinId)
                .last("LIMIT 1"));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (!VisitorCheckin.STATUS_CHECKED_IN.equals(checkin.getStatus())
                && !VisitorCheckin.STATUS_IN_SITE.equals(checkin.getStatus())) {
            throw new ServiceException("当前到访状态不允许发放通行证");
        }

        String passType = StringUtils.hasText(request.getPassType())
                ? ValueFormats.requireText(request.getPassType(), "通行证类型", 24) : VisitorPass.TYPE_TEMPORARY;
        if (!PASS_TYPES.contains(passType)) {
            throw new ServiceException("通行证类型不合法（TEMPORARY/VIP/VEHICLE/CONTRACTOR/OTHER）");
        }

        Long existingCard = passMapper.selectCount(Wrappers.<VisitorPass>lambdaQuery()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getPassCardNo, passCardNo));
        if (existingCard != null && existingCard > 0L) {
            throw new ServiceException("通行证卡号已存在");
        }

        LocalDateTime validFrom = VisitorDateTimes.require(validFromRaw, "有效开始时间");
        LocalDateTime validTo = VisitorDateTimes.require(validToRaw, "有效结束时间");
        if (!validTo.isAfter(validFrom)) {
            throw new ServiceException("有效结束时间必须晚于有效开始时间");
        }
        if (Duration.between(validFrom, validTo).compareTo(MAX_VALIDITY) > 0) {
            throw new ServiceException("通行证有效期不能超过 12 小时");
        }
        if (checkin.getExpectedLeaveAt() != null && validTo.isAfter(checkin.getExpectedLeaveAt())) {
            throw new ServiceException("通行证有效期不能超过申报离开时间");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!validTo.isAfter(now)) {
            throw new ServiceException("通行证有效期已过期");
        }

        VisitorPass pass = new VisitorPass();
        pass.setCompanyId(companyId);
        pass.setPassNo(numberGenerator.next(BIZ_CREATE, null));
        pass.setPassType(passType);
        pass.setCheckinId(checkinId);
        pass.setVisitorId(checkin.getVisitorId());
        pass.setPassCardNo(passCardNo);
        pass.setIssueAt(now);
        pass.setValidFrom(validFrom);
        pass.setValidTo(validTo);
        pass.setAccessScope(trimToNullRaw(request.getAccessScope()));
        pass.setAccessTimeRule(trimToNullRaw(request.getAccessTimeRule()));
        pass.setPassStatus(VisitorPass.STATUS_ACTIVE);
        pass.setIssuedBy(operator.getOperatorId());
        pass.setRemark(ValueFormats.trimToNull(request.getRemark(), 500, "备注"));
        pass.setCreatedBy(operator.getOperatorId());
        pass.setCreatedAt(now);
        pass.setUpdatedBy(operator.getOperatorId());
        pass.setUpdatedAt(now);
        pass.setVersionNo(1);
        pass.setDelFlag("0");
        try {
            passMapper.insert(pass);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("通行证卡号已存在");
        }

        if (request.getLocations() != null && !request.getLocations().isEmpty()) {
            Set<Long> seen = new HashSet<>();
            for (VisitorPassLocationInput input : request.getLocations()) {
                if (input == null) {
                    continue;
                }
                Long locationId = ValueFormats.requireId(input.getLocationId(), "通行地点");
                if (!seen.add(locationId)) {
                    throw new ServiceException("通行地点重复");
                }
                String accessType = StringUtils.hasText(input.getAccessType())
                        ? ValueFormats.requireText(input.getAccessType(), "地点通行权限", 20)
                        : VisitorPassLocation.ACCESS_ALLOW;
                if (!VisitorPassLocation.ACCESS_ALLOW.equals(accessType)
                        && !VisitorPassLocation.ACCESS_DENY.equals(accessType)) {
                    throw new ServiceException("地点通行权限不合法（ALLOW/DENY）");
                }
                LocalDateTime locValidFrom = VisitorDateTimes.parse(input.getValidFrom(), "地点授权开始时间");
                LocalDateTime locValidTo = VisitorDateTimes.parse(input.getValidTo(), "地点授权结束时间");
                if (locValidFrom != null && locValidTo != null && !locValidTo.isAfter(locValidFrom)) {
                    throw new ServiceException("地点授权结束时间必须晚于开始时间");
                }
                VisitorPassLocation location = new VisitorPassLocation();
                location.setCompanyId(companyId);
                location.setPassId(pass.getId());
                location.setLocationId(locationId);
                location.setAccessType(accessType);
                location.setValidFrom(locValidFrom);
                location.setValidTo(locValidTo);
                location.setRemark(ValueFormats.trimToNull(input.getRemark(), 500, "备注"));
                location.setCreatedAt(now);
                locationMapper.insert(location);
            }
        }

        Map<String, Object> afterHistory = new HashMap<>();
        afterHistory.put("passStatus", VisitorPass.STATUS_ACTIVE);
        afterHistory.put("validFrom", VisitorDateTimes.format(validFrom));
        afterHistory.put("validTo", VisitorDateTimes.format(validTo));
        recordHistory(companyId, pass.getId(), VisitorPassHistory.CHANGE_ISSUE, null, afterHistory,
                "发放", operator, now);

        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("passNo", pass.getPassNo());
        snapshot.put("passCardNo", passCardNo);
        snapshot.put("checkinId", checkinId);
        snapshot.put("passStatus", VisitorPass.STATUS_ACTIVE);
        snapshot.put("validFrom", VisitorDateTimes.format(validFrom));
        snapshot.put("validTo", VisitorDateTimes.format(validTo));
        auditSupport.logBusiness(companyId, BIZ_TYPE, pass.getId(), "CREATE", null, snapshot,
                "发放通行证", operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, pass.getId(), companyId, operator.getOperatorId());
        return pass.getId();
    }

    // ------------------------------------------------------------ 归还

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnPass(Long companyId, Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorPass pass = require(companyId, id);
        if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许归还");
        }
        requireVersion(version, pass.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        int rows = passMapper.update(null, Wrappers.<VisitorPass>lambdaUpdate()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getId, id)
                .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                .eq(VisitorPass::getVersionNo, version)
                .set(VisitorPass::getPassStatus, VisitorPass.STATUS_RETURNED)
                .set(VisitorPass::getReturnedAt, now)
                .set(VisitorPass::getReturnedBy, operator.getOperatorId())
                .set(VisitorPass::getUpdatedBy, operator.getOperatorId())
                .set(VisitorPass::getUpdatedAt, now)
                .set(VisitorPass::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("passStatus", VisitorPass.STATUS_ACTIVE);
        Map<String, Object> after = new HashMap<>();
        after.put("passStatus", VisitorPass.STATUS_RETURNED);
        after.put("returnedAt", VisitorDateTimes.format(now));
        recordHistory(companyId, id, VisitorPassHistory.CHANGE_RETURN, before, after, "归还", operator, now);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("passNo", pass.getPassNo());
        snapshot.put("passStatus", VisitorPass.STATUS_RETURNED);
        snapshot.put("returnedAt", VisitorDateTimes.format(now));
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE", before, snapshot, "归还通行证", operator);
    }

    // ------------------------------------------------------------ 撤销

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String text = ValueFormats.requireText(reason, "撤销原因", 500);
        VisitorPass pass = require(companyId, id);
        if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许撤销");
        }
        requireVersion(version, pass.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        int rows = passMapper.update(null, Wrappers.<VisitorPass>lambdaUpdate()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getId, id)
                .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                .eq(VisitorPass::getVersionNo, version)
                .set(VisitorPass::getPassStatus, VisitorPass.STATUS_REVOKED)
                .set(VisitorPass::getRevokedAt, now)
                .set(VisitorPass::getRevokedBy, operator.getOperatorId())
                .set(VisitorPass::getRevokeReason, text)
                .set(VisitorPass::getUpdatedBy, operator.getOperatorId())
                .set(VisitorPass::getUpdatedAt, now)
                .set(VisitorPass::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("passStatus", VisitorPass.STATUS_ACTIVE);
        Map<String, Object> after = new HashMap<>();
        after.put("passStatus", VisitorPass.STATUS_REVOKED);
        after.put("revokedAt", VisitorDateTimes.format(now));
        after.put("revokeReason", text);
        recordHistory(companyId, id, VisitorPassHistory.CHANGE_REVOKE, before, after, text, operator, now);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("passNo", pass.getPassNo());
        snapshot.putAll(after);
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE", before, snapshot,
                "撤销通行证", operator);
    }

    // ------------------------------------------------------------ 延期

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void extend(VisitorPassExtendRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long id = ValueFormats.requireId(request.getId(), "通行证");
        VisitorPass pass = require(companyId, id);
        if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许延期");
        }
        requireVersion(request.getVersion(), pass.getVersionNo());
        LocalDateTime newValidTo = VisitorDateTimes.require(request.getNewValidTo(), "新有效期");
        if (!newValidTo.isAfter(pass.getValidTo())) {
            throw new ServiceException("新有效期必须晚于当前有效期");
        }
        if (Duration.between(pass.getValidFrom(), newValidTo).compareTo(MAX_VALIDITY) > 0) {
            throw new ServiceException("通行证有效期不能超过 12 小时");
        }
        String reason = ValueFormats.requireText(request.getReason(), "延期原因", 500);
        VisitorCheckin checkin = checkinMapper.selectOne(Wrappers.<VisitorCheckin>lambdaQuery()
                .eq(VisitorCheckin::getCompanyId, companyId)
                .eq(VisitorCheckin::getId, pass.getCheckinId())
                .last("LIMIT 1"));
        if (checkin == null) {
            throw new ServiceException("到访登记不存在");
        }
        if (checkin.getExpectedLeaveAt() != null && newValidTo.isAfter(checkin.getExpectedLeaveAt())) {
            throw new ServiceException("通行证有效期不能超过申报离开时间");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = passMapper.update(null, Wrappers.<VisitorPass>lambdaUpdate()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getId, id)
                .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                .eq(VisitorPass::getVersionNo, request.getVersion())
                .set(VisitorPass::getValidTo, newValidTo)
                .set(VisitorPass::getUpdatedBy, operator.getOperatorId())
                .set(VisitorPass::getUpdatedAt, now)
                .set(VisitorPass::getVersionNo, ValueFormats.nextVersion(request.getVersion())));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("passStatus", pass.getPassStatus());
        before.put("validTo", VisitorDateTimes.format(pass.getValidTo()));
        Map<String, Object> after = new HashMap<>();
        after.put("passStatus", pass.getPassStatus());
        after.put("validTo", VisitorDateTimes.format(newValidTo));
        recordHistory(companyId, id, VisitorPassHistory.CHANGE_EXTEND, before, after, reason, operator, now);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("passNo", pass.getPassNo());
        snapshot.put("validTo", VisitorDateTimes.format(newValidTo));
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "UPDATE", before, snapshot, reason, operator);
    }

    // ------------------------------------------------------------ 挂失

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markLost(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String text = ValueFormats.trimToNull(reason, 500, "挂失原因");
        VisitorPass pass = require(companyId, id);
        if (!VisitorPass.STATUS_ACTIVE.equals(pass.getPassStatus())) {
            throw new ServiceException("当前通行证状态不允许挂失");
        }
        requireVersion(version, pass.getVersionNo());
        LocalDateTime now = LocalDateTime.now();
        int rows = passMapper.update(null, Wrappers.<VisitorPass>lambdaUpdate()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getId, id)
                .eq(VisitorPass::getPassStatus, VisitorPass.STATUS_ACTIVE)
                .eq(VisitorPass::getVersionNo, version)
                .set(VisitorPass::getPassStatus, VisitorPass.STATUS_LOST)
                .set(VisitorPass::getUpdatedBy, operator.getOperatorId())
                .set(VisitorPass::getUpdatedAt, now)
                .set(VisitorPass::getVersionNo, ValueFormats.nextVersion(version)));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("passStatus", VisitorPass.STATUS_ACTIVE);
        Map<String, Object> after = new HashMap<>();
        after.put("passStatus", VisitorPass.STATUS_LOST);
        recordHistory(companyId, id, VisitorPassHistory.CHANGE_LOST, before, after,
                text != null ? text : "挂失", operator, now);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("passNo", pass.getPassNo());
        snapshot.put("passStatus", VisitorPass.STATUS_LOST);
        auditSupport.logBusiness(companyId, BIZ_TYPE, id, "STATUS_CHANGE", before, snapshot,
                text != null ? text : "挂失", operator);
    }

    // ------------------------------------------------------------ 内部

    private VisitorPass require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或通行证ID");
        }
        VisitorPass pass = passMapper.selectOne(Wrappers.<VisitorPass>lambdaQuery()
                .eq(VisitorPass::getCompanyId, companyId)
                .eq(VisitorPass::getId, id)
                .last("LIMIT 1"));
        if (pass == null) {
            throw new ServiceException("通行证不存在");
        }
        return pass;
    }

    private static void requireVersion(Integer version, Integer current) {
        if (version == null || !version.equals(current)) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
    }

    private void recordHistory(Long companyId, Long passId, String changeType, Object before, Object after,
                               String reason, OperatorContext operator, LocalDateTime now) {
        VisitorPassHistory history = new VisitorPassHistory();
        history.setCompanyId(companyId);
        history.setPassId(passId);
        history.setChangeType(changeType);
        history.setBeforeSnapshot(before == null ? null : auditSupport.toJson(before));
        history.setAfterSnapshot(auditSupport.toJson(after));
        history.setChangeReason(reason);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        historyMapper.insert(history);
    }

    private VisitorPassVO toVO(VisitorPass pass) {
        VisitorPassVO vo = new VisitorPassVO();
        vo.setId(ValueFormats.id(pass.getId()));
        vo.setCompanyId(ValueFormats.id(pass.getCompanyId()));
        vo.setPassNo(pass.getPassNo());
        vo.setPassType(pass.getPassType());
        vo.setCheckinId(ValueFormats.id(pass.getCheckinId()));
        vo.setVisitorId(ValueFormats.id(pass.getVisitorId()));
        vo.setPassCardNo(pass.getPassCardNo());
        vo.setIssueAt(ValueFormats.dateTime(pass.getIssueAt()));
        vo.setValidFrom(ValueFormats.dateTime(pass.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(pass.getValidTo()));
        vo.setAccessScope(pass.getAccessScope());
        vo.setAccessTimeRule(pass.getAccessTimeRule());
        vo.setPassStatus(pass.getPassStatus());
        vo.setIssuedBy(ValueFormats.id(pass.getIssuedBy()));
        vo.setReturnedAt(ValueFormats.dateTime(pass.getReturnedAt()));
        vo.setReturnedBy(ValueFormats.id(pass.getReturnedBy()));
        vo.setRevokedAt(ValueFormats.dateTime(pass.getRevokedAt()));
        vo.setRevokedBy(ValueFormats.id(pass.getRevokedBy()));
        vo.setRevokeReason(pass.getRevokeReason());
        vo.setRemark(pass.getRemark());
        vo.setCreatedBy(ValueFormats.id(pass.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(pass.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(pass.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(pass.getUpdatedAt()));
        vo.setVersion(pass.getVersionNo());
        return vo;
    }

    private VisitorPassLocationVO toLocationVO(VisitorPassLocation location) {
        VisitorPassLocationVO vo = new VisitorPassLocationVO();
        vo.setId(ValueFormats.id(location.getId()));
        vo.setPassId(ValueFormats.id(location.getPassId()));
        vo.setLocationId(ValueFormats.id(location.getLocationId()));
        vo.setAccessType(location.getAccessType());
        vo.setValidFrom(ValueFormats.dateTime(location.getValidFrom()));
        vo.setValidTo(ValueFormats.dateTime(location.getValidTo()));
        vo.setRemark(location.getRemark());
        return vo;
    }

    private VisitorPassHistoryVO toHistoryVO(VisitorPassHistory history) {
        VisitorPassHistoryVO vo = new VisitorPassHistoryVO();
        vo.setId(ValueFormats.id(history.getId()));
        vo.setPassId(ValueFormats.id(history.getPassId()));
        vo.setChangeType(history.getChangeType());
        vo.setBeforeSnapshot(history.getBeforeSnapshot());
        vo.setAfterSnapshot(history.getAfterSnapshot());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(ValueFormats.id(history.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(history.getOperatedAt()));
        return vo;
    }

    private static String trimToNullRaw(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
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
