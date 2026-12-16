package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorIdentity;
import com.bory.gad.visitor.domain.VisitorRestriction;
import com.bory.gad.visitor.domain.VisitorRestrictionReview;
import com.bory.gad.visitor.dto.VisitorRestrictionExtendRequest;
import com.bory.gad.visitor.dto.VisitorRestrictionQuery;
import com.bory.gad.visitor.dto.VisitorRestrictionRequest;
import com.bory.gad.visitor.mapper.VisitorIdentityMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.mapper.VisitorRestrictionMapper;
import com.bory.gad.visitor.mapper.VisitorRestrictionReviewMapper;
import com.bory.gad.visitor.service.VisitorRestrictionService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.VisitorRestrictionReviewVO;
import com.bory.gad.visitor.vo.VisitorRestrictionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 访客限制名单读写服务（05.11）。
 *
 * <p>四要素必填：原因 / 期限 / 审批人 / 依据；新建为 PENDING，须由提出人以外的审批人复核确认后才置 ACTIVE；
 * 到期自动失效通过 {@code expireOverdue} 幂等维护语句在列表/详情读取入口前执行。
 */
@Service
public class VisitorRestrictionServiceImpl implements VisitorRestrictionService {

    private static final String BIZ = "VISITOR_RESTRICTION";

    private static final String BIZ_CREATE = "VISITOR_RESTRICTION_CREATE";

    private static final String VISITOR_STATUS_ACTIVE = "ACTIVE";

    private static final int PAGE_MAX_SIZE = 200;

    private static final int STATUS_REASON_MAX = 500;

    private static final int HISTORY_REASON_MAX = 1000;

    private final VisitorRestrictionMapper restrictionMapper;

    private final VisitorRestrictionReviewMapper reviewMapper;

    private final VisitorMapper visitorMapper;

    private final VisitorIdentityMapper visitorIdentityMapper;

    private final CompanyScopeResolver companyScopeResolver;

    private final IdempotencyGuard idempotencyGuard;

    private final AuditTrail auditTrail;

    private final VisitorAuditSupport visitorAuditSupport;

    public VisitorRestrictionServiceImpl(VisitorRestrictionMapper restrictionMapper,
                                         VisitorRestrictionReviewMapper reviewMapper,
                                         VisitorMapper visitorMapper,
                                         VisitorIdentityMapper visitorIdentityMapper,
                                         CompanyScopeResolver companyScopeResolver,
                                         IdempotencyGuard idempotencyGuard,
                                         AuditTrail auditTrail,
                                         VisitorAuditSupport visitorAuditSupport) {
        this.restrictionMapper = restrictionMapper;
        this.reviewMapper = reviewMapper;
        this.visitorMapper = visitorMapper;
        this.visitorIdentityMapper = visitorIdentityMapper;
        this.companyScopeResolver = companyScopeResolver;
        this.idempotencyGuard = idempotencyGuard;
        this.auditTrail = auditTrail;
        this.visitorAuditSupport = visitorAuditSupport;
    }

    // ------------------------------------------------------------------ 读侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IPage<VisitorRestrictionVO> page(VisitorRestrictionQuery query) {
        Long companyId = query.getCompanyId();
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        restrictionMapper.expireOverdue(companyId);
        LambdaQueryWrapper<VisitorRestriction> wrapper = Wrappers.<VisitorRestriction>lambdaQuery()
                .eq(VisitorRestriction::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getRestrictionType()), VisitorRestriction::getRestrictionType,
                        trim(query.getRestrictionType()))
                .eq(StringUtils.hasText(query.getStatus()), VisitorRestriction::getStatus,
                        trim(query.getStatus()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(VisitorRestriction::getVisitorName, keyword)
                    .or().like(VisitorRestriction::getRestrictionReason, keyword));
        }
        wrapper.orderByDesc(VisitorRestriction::getCreatedAt).orderByDesc(VisitorRestriction::getId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        IPage<VisitorRestriction> source = restrictionMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<VisitorRestrictionVO> out = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<VisitorRestrictionVO> records = new ArrayList<>();
        for (VisitorRestriction row : source.getRecords()) {
            records.add(toVO(row));
        }
        out.setRecords(records);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VisitorRestrictionVO detail(Long companyId, Long id) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        restrictionMapper.expireOverdue(companyId);
        VisitorRestriction current = require(companyId, id);
        VisitorRestrictionVO vo = toVO(current);
        List<VisitorRestrictionReview> reviews = reviewMapper.selectList(
                Wrappers.<VisitorRestrictionReview>lambdaQuery()
                        .eq(VisitorRestrictionReview::getCompanyId, companyId)
                        .eq(VisitorRestrictionReview::getRestrictionId, id)
                        .orderByDesc(VisitorRestrictionReview::getReviewedAt)
                        .orderByDesc(VisitorRestrictionReview::getId));
        List<VisitorRestrictionReviewVO> reviewVOs = new ArrayList<>();
        for (VisitorRestrictionReview review : reviews) {
            reviewVOs.add(toReviewVO(review));
        }
        vo.setReviews(reviewVOs);
        return vo;
    }

    // ------------------------------------------------------------------ 写侧

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorRestrictionRequest request, String idempotencyKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(idempotencyKey);
        Long visitorId = ValueFormats.requireId(request.getVisitorId(), "访客档案");
        String restrictionType = ValueFormats.requireText(request.getRestrictionType(), "限制类型", 24);
        if (!VisitorRestriction.TYPE_DENY.equals(restrictionType)
                && !VisitorRestriction.TYPE_REVIEW.equals(restrictionType)
                && !VisitorRestriction.TYPE_RESTRICTED_ACCESS.equals(restrictionType)) {
            throw new ServiceException("限制类型不合法，须为 DENY/REVIEW/RESTRICTED_ACCESS");
        }
        String restrictionReason = ValueFormats.requireText(request.getRestrictionReason(), "限制原因", 2000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(
                String.valueOf(companyId),
                String.valueOf(visitorId),
                restrictionType,
                restrictionReason.substring(0, Math.min(restrictionReason.length(), 100))));
        Long replay = idempotencyGuard.findReplayResult(BIZ_CREATE, key, fingerprint);
        if (replay != null) {
            return replay;
        }
        String reasonCode = ValueFormats.trimToNull(request.getReasonCode(), 32, "原因编码");
        if (reasonCode == null) {
            reasonCode = VisitorRestriction.DEFAULT_REASON_CODE;
        }
        String evidenceRef = ValueFormats.requireText(request.getEvidenceRef(), "限制依据", 500);
        LocalDateTime effectiveFrom = VisitorDateTimes.orNow(request.getEffectiveFrom(), "生效时间");
        LocalDateTime effectiveTo = VisitorDateTimes.parse(request.getEffectiveTo(), "失效时间");
        if (effectiveTo == null) {
            effectiveTo = effectiveFrom.plusYears(1L);
        }
        if (!effectiveTo.isAfter(effectiveFrom)) {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        Visitor visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getCompanyId, companyId)
                .eq(Visitor::getId, visitorId));
        if (visitor == null) {
            throw new ServiceException("访客档案不存在");
        }
        if (!VISITOR_STATUS_ACTIVE.equals(visitor.getVisitorStatus())) {
            throw new ServiceException("访客档案已合并或不可用");
        }
        String identityType = null;
        String identityHash = null;
        List<VisitorIdentity> identities = visitorIdentityMapper.selectList(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getCompanyId, companyId)
                .eq(VisitorIdentity::getVisitorId, visitorId)
                .orderByDesc(VisitorIdentity::getIsPrimary)
                .orderByAsc(VisitorIdentity::getId));
        if (identities != null && !identities.isEmpty()) {
            VisitorIdentity primary = identities.get(0);
            identityType = primary.getDocType();
            identityHash = primary.getDocNoHash();
        }
        LocalDateTime now = LocalDateTime.now();
        VisitorRestriction entity = new VisitorRestriction();
        entity.setCompanyId(companyId);
        entity.setVisitorId(visitorId);
        entity.setVisitorName(visitor.getVisitorName());
        entity.setIdentityType(identityType);
        entity.setIdentityHash(identityHash);
        entity.setMobileHash(visitor.getMobileHash());
        entity.setRestrictionType(restrictionType);
        entity.setReasonCode(reasonCode);
        entity.setRestrictionReason(restrictionReason);
        entity.setEvidenceRef(evidenceRef);
        entity.setSourceExceptionId(request.getSourceExceptionId());
        entity.setScope(VisitorRestriction.SCOPE_COMPANY);
        entity.setEffectiveFrom(effectiveFrom);
        entity.setEffectiveTo(effectiveTo);
        entity.setStatus(VisitorRestriction.STATUS_PENDING);
        entity.setProposedBy(operator.getOperatorId());
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        restrictionMapper.insert(entity);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null, snapshot(entity), null, operator);
        idempotencyGuard.record(BIZ_CREATE, key, fingerprint, entity.getId(), companyId, operator.getOperatorId());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long id, Integer version, String note) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorRestriction current = require(companyId, id);
        if (!VisitorRestriction.STATUS_PENDING.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许复核确认，仅待复核的限制记录可确认");
        }
        if (operator.getOperatorId().equals(current.getProposedBy())) {
            throw new ServiceException("限制名单须由提出人以外的审批人复核确认");
        }
        checkVersion(version, current.getVersionNo());
        String noteText = ValueFormats.trimToNull(note, HISTORY_REASON_MAX, "复核说明");
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorRestriction.STATUS_ACTIVE);
        current.setConfirmedBy(operator.getOperatorId());
        current.setConfirmedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = restrictionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        insertReview(companyId, id, VisitorRestrictionReview.ACTION_CONFIRM,
                VisitorRestrictionReview.RESULT_APPROVED, operator.getOperatorId(), noteText, now);
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "CONFIRM",
                operator, truncate(noteText, STATUS_REASON_MAX));
        auditTrail.logReview(companyId, BIZ, id, null, VisitorRestrictionReview.ACTION_CONFIRM,
                fromStatus, current.getStatus(), operator, noteText, "CONFIRM");
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "CONFIRM", before, snapshot(current), noteText, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorRestriction current = require(companyId, id);
        if (!VisitorRestriction.STATUS_PENDING.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许复核驳回，仅待复核的限制记录可驳回");
        }
        String text = ValueFormats.requireText(reason, "驳回原因", HISTORY_REASON_MAX);
        checkVersion(version, current.getVersionNo());
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorRestriction.STATUS_REVOKED);
        current.setRevokeReason(truncate("复核驳回：" + text, HISTORY_REASON_MAX));
        current.setRevokedBy(operator.getOperatorId());
        current.setRevokedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = restrictionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        insertReview(companyId, id, VisitorRestrictionReview.ACTION_REJECT,
                VisitorRestrictionReview.RESULT_REJECTED, operator.getOperatorId(), text, now);
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "REJECT",
                operator, truncate(text, STATUS_REASON_MAX));
        auditTrail.logReview(companyId, BIZ, id, null, VisitorRestrictionReview.ACTION_REJECT,
                fromStatus, current.getStatus(), operator, text, "REJECT");
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "REVOKE", before, snapshot(current), text, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long companyId, Long id, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorRestriction current = require(companyId, id);
        if (!VisitorRestriction.STATUS_PENDING.equals(current.getStatus())
                && !VisitorRestriction.STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许解除，仅待复核或生效中的限制记录可解除");
        }
        String text = ValueFormats.requireText(reason, "解除原因", HISTORY_REASON_MAX);
        checkVersion(version, current.getVersionNo());
        Map<String, Object> before = snapshot(current);
        String fromStatus = current.getStatus();
        LocalDateTime now = LocalDateTime.now();
        current.setStatus(VisitorRestriction.STATUS_REVOKED);
        current.setRevokeReason(text);
        current.setRevokedBy(operator.getOperatorId());
        current.setRevokedAt(now);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = restrictionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        insertReview(companyId, id, VisitorRestrictionReview.ACTION_REVOKE,
                VisitorRestrictionReview.RESULT_APPROVED, operator.getOperatorId(), text, now);
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", fromStatus, current.getStatus(), "REVOKE",
                operator, truncate(text, STATUS_REASON_MAX));
        auditTrail.logReview(companyId, BIZ, id, null, VisitorRestrictionReview.ACTION_REVOKE,
                fromStatus, current.getStatus(), operator, text, "REVOKE");
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "REVOKE", before, snapshot(current), text, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void extend(Long id, VisitorRestrictionExtendRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorRestriction current = require(companyId, id);
        if (!VisitorRestriction.STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("当前状态不允许延期，仅生效中的限制记录可延期");
        }
        LocalDateTime newEffectiveTo = VisitorDateTimes.require(request.getNewEffectiveTo(), "新失效时间");
        String reasonText = ValueFormats.trimToNull(request.getReason(), HISTORY_REASON_MAX, "延期原因");
        checkVersion(request.getVersion(), current.getVersionNo());
        if (current.getEffectiveTo() == null) {
            throw new ServiceException("当前限制无失效期限，无需延期");
        }
        if (!newEffectiveTo.isAfter(current.getEffectiveTo())) {
            throw new ServiceException("新失效时间必须晚于当前失效时间");
        }
        Map<String, Object> before = snapshot(current);
        LocalDateTime now = LocalDateTime.now();
        current.setEffectiveTo(newEffectiveTo);
        current.setUpdatedBy(operator.getOperatorId());
        current.setUpdatedAt(now);
        int rows = restrictionMapper.updateById(current);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        insertReview(companyId, id, VisitorRestrictionReview.ACTION_EXTEND,
                VisitorRestrictionReview.RESULT_APPROVED, operator.getOperatorId(), reasonText, now);
        auditTrail.logStatus(companyId, BIZ, id, "BUSINESS", VisitorRestriction.STATUS_ACTIVE,
                VisitorRestriction.STATUS_ACTIVE, "EXTEND", operator, truncate(reasonText, STATUS_REASON_MAX));
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", before, snapshot(current), reasonText, operator);
    }

    // ------------------------------------------------------------------ 内部

    private VisitorRestriction require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或限制记录ID");
        }
        VisitorRestriction current = restrictionMapper.selectOne(Wrappers.<VisitorRestriction>lambdaQuery()
                .eq(VisitorRestriction::getCompanyId, companyId)
                .eq(VisitorRestriction::getId, id));
        if (current == null) {
            throw new ServiceException("限制记录不存在或已删除");
        }
        return current;
    }

    private void insertReview(Long companyId, Long restrictionId, String reviewAction, String reviewResult,
                              Long reviewerId, String reviewReason, LocalDateTime now) {
        VisitorRestrictionReview review = new VisitorRestrictionReview();
        review.setCompanyId(companyId);
        review.setRestrictionId(restrictionId);
        review.setReviewAction(reviewAction);
        review.setReviewResult(reviewResult);
        review.setReviewerId(reviewerId);
        review.setReviewReason(reviewReason);
        review.setReviewedAt(now);
        review.setCreatedAt(now);
        reviewMapper.insert(review);
    }

    private static void checkVersion(Integer version, Integer currentVersion) {
        if (version != null && !version.equals(currentVersion)) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
    }

    private static Map<String, Object> snapshot(VisitorRestriction e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("visitorId", e.getVisitorId());
        map.put("visitorName", e.getVisitorName());
        map.put("restrictionType", e.getRestrictionType());
        map.put("reasonCode", e.getReasonCode());
        map.put("restrictionReason", e.getRestrictionReason());
        map.put("evidenceRef", e.getEvidenceRef());
        map.put("sourceExceptionId", e.getSourceExceptionId());
        map.put("scope", e.getScope());
        map.put("effectiveFrom", e.getEffectiveFrom());
        map.put("effectiveTo", e.getEffectiveTo());
        map.put("status", e.getStatus());
        map.put("proposedBy", e.getProposedBy());
        map.put("confirmedBy", e.getConfirmedBy());
        map.put("confirmedAt", e.getConfirmedAt());
        map.put("revokeReason", e.getRevokeReason());
        map.put("revokedBy", e.getRevokedBy());
        map.put("revokedAt", e.getRevokedAt());
        return map;
    }

    private static VisitorRestrictionVO toVO(VisitorRestriction e) {
        VisitorRestrictionVO vo = new VisitorRestrictionVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setCompanyId(ValueFormats.id(e.getCompanyId()));
        vo.setVisitorId(ValueFormats.id(e.getVisitorId()));
        vo.setVisitorName(e.getVisitorName());
        vo.setRestrictionType(e.getRestrictionType());
        vo.setReasonCode(e.getReasonCode());
        vo.setRestrictionReason(e.getRestrictionReason());
        vo.setEvidenceRef(e.getEvidenceRef());
        vo.setSourceExceptionId(ValueFormats.id(e.getSourceExceptionId()));
        vo.setScope(e.getScope());
        vo.setEffectiveFrom(ValueFormats.dateTime(e.getEffectiveFrom()));
        vo.setEffectiveTo(ValueFormats.dateTime(e.getEffectiveTo()));
        vo.setStatus(e.getStatus());
        vo.setProposedBy(ValueFormats.id(e.getProposedBy()));
        vo.setConfirmedBy(ValueFormats.id(e.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(e.getConfirmedAt()));
        vo.setRevokeReason(e.getRevokeReason());
        vo.setRevokedBy(ValueFormats.id(e.getRevokedBy()));
        vo.setRevokedAt(ValueFormats.dateTime(e.getRevokedAt()));
        vo.setRemark(e.getRemark());
        vo.setCreatedBy(ValueFormats.id(e.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(e.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(e.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(e.getUpdatedAt()));
        vo.setVersion(e.getVersionNo());
        return vo;
    }

    private static VisitorRestrictionReviewVO toReviewVO(VisitorRestrictionReview e) {
        VisitorRestrictionReviewVO vo = new VisitorRestrictionReviewVO();
        vo.setId(ValueFormats.id(e.getId()));
        vo.setRestrictionId(ValueFormats.id(e.getRestrictionId()));
        vo.setReviewAction(e.getReviewAction());
        vo.setReviewResult(e.getReviewResult());
        vo.setReviewerId(ValueFormats.id(e.getReviewerId()));
        vo.setReviewReason(e.getReviewReason());
        vo.setReviewedAt(ValueFormats.dateTime(e.getReviewedAt()));
        return vo;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
