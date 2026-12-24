package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.Visitor;
import com.bory.gad.visitor.domain.VisitorDataAccessLog;
import com.bory.gad.visitor.domain.VisitorIdentity;
import com.bory.gad.visitor.domain.VisitorMergeLog;
import com.bory.gad.visitor.domain.VisitorOrganizationContact;
import com.bory.gad.visitor.domain.VisitorQualification;
import com.bory.gad.visitor.dto.VisitorContactRequest;
import com.bory.gad.visitor.dto.VisitorDataAccessQuery;
import com.bory.gad.visitor.dto.VisitorMergeRequest;
import com.bory.gad.visitor.dto.VisitorProfileQuery;
import com.bory.gad.visitor.dto.VisitorProfileUpdateRequest;
import com.bory.gad.visitor.dto.VisitorQualificationRequest;
import com.bory.gad.visitor.dto.VisitorQuickCreateRequest;
import com.bory.gad.visitor.mapper.VisitorDataAccessLogMapper;
import com.bory.gad.visitor.mapper.VisitorIdentityMapper;
import com.bory.gad.visitor.mapper.VisitorMapper;
import com.bory.gad.visitor.mapper.VisitorMergeLogMapper;
import com.bory.gad.visitor.mapper.VisitorOrganizationContactMapper;
import com.bory.gad.visitor.mapper.VisitorQualificationMapper;
import com.bory.gad.visitor.service.VisitorProfileService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.support.VisitorIdentityCrypto;
import com.bory.gad.visitor.vo.VisitorDataAccessLogVO;
import com.bory.gad.visitor.vo.VisitorIdentityVO;
import com.bory.gad.visitor.vo.VisitorOrganizationContactVO;
import com.bory.gad.visitor.vo.VisitorProfileDetailVO;
import com.bory.gad.visitor.vo.VisitorProfileVO;
import com.bory.gad.visitor.vo.VisitorQualificationVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 访客档案读写编排（GAD-05.1）。
 *
 * <p>低敏列表/详情一律只出掩码（mobileMasked / docNoMasked），明文仅经带审计的 reveal 端点返回；
 * 合并只迁移引用并留痕，不物理删除任何历史记录。
 */
@Service
public class VisitorProfileServiceImpl implements VisitorProfileService {

    private static final String BIZ_VISITOR = "VISITOR";

    private static final String BIZ_QUALIFICATION = "VISITOR_QUALIFICATION";

    private static final String BIZ_CONTACT = "VISITOR_CONTACT";

    private static final int PAGE_MAX_SIZE = 200;

    private static final List<String> VISITOR_CATEGORIES = Arrays.asList(
            Visitor.CATEGORY_CUSTOMER, Visitor.CATEGORY_SUPPLIER, Visitor.CATEGORY_PARTNER,
            Visitor.CATEGORY_GOVERNMENT, Visitor.CATEGORY_OTHER);

    private static final List<String> VISITOR_DOC_TYPES = Arrays.asList(
            "ID_CARD", "PASSPORT", "HK_MACAO_PASS", "TAIWAN_PASS", "OTHER");

    private final VisitorMapper visitorMapper;

    private final VisitorIdentityMapper visitorIdentityMapper;

    private final VisitorOrganizationContactMapper visitorOrganizationContactMapper;

    private final VisitorQualificationMapper visitorQualificationMapper;

    private final VisitorMergeLogMapper visitorMergeLogMapper;

    private final VisitorDataAccessLogMapper visitorDataAccessLogMapper;

    private final VisitorIdentityCrypto visitorIdentityCrypto;

    private final VisitorAuditSupport visitorAuditSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    public VisitorProfileServiceImpl(VisitorMapper visitorMapper,
                                     VisitorIdentityMapper visitorIdentityMapper,
                                     VisitorOrganizationContactMapper visitorOrganizationContactMapper,
                                     VisitorQualificationMapper visitorQualificationMapper,
                                     VisitorMergeLogMapper visitorMergeLogMapper,
                                     VisitorDataAccessLogMapper visitorDataAccessLogMapper,
                                     VisitorIdentityCrypto visitorIdentityCrypto,
                                     VisitorAuditSupport visitorAuditSupport,
                                     BusinessNumberGenerator numberGenerator,
                                     AuditTrail auditTrail) {
        this.visitorMapper = visitorMapper;
        this.visitorIdentityMapper = visitorIdentityMapper;
        this.visitorOrganizationContactMapper = visitorOrganizationContactMapper;
        this.visitorQualificationMapper = visitorQualificationMapper;
        this.visitorMergeLogMapper = visitorMergeLogMapper;
        this.visitorDataAccessLogMapper = visitorDataAccessLogMapper;
        this.visitorIdentityCrypto = visitorIdentityCrypto;
        this.visitorAuditSupport = visitorAuditSupport;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
    }

    // ------------------------------------------------------------ 档案查询

    @Override
    public IPage<VisitorProfileVO> page(VisitorProfileQuery query) {
        LambdaQueryWrapper<Visitor> wrapper = Wrappers.<Visitor>lambdaQuery()
                .eq(StringUtils.hasText(query.getVisitorCategory()), Visitor::getVisitorCategory,
                        trim(query.getVisitorCategory()))
                .eq(StringUtils.hasText(query.getVisitorStatus()), Visitor::getVisitorStatus,
                        trim(query.getVisitorStatus()))
                .eq(StringUtils.hasText(query.getSource()), Visitor::getSource, trim(query.getSource()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Visitor::getVisitorName, keyword)
                    .or().like(Visitor::getVisitorCode, keyword)
                    .or().like(Visitor::getUnitName, keyword));
        }
        wrapper.orderByDesc(Visitor::getCreatedAt).orderByDesc(Visitor::getId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        IPage<Visitor> result = visitorMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Map<Long, VisitorIdentity> primaryMap = primaryIdentities( result.getRecords());
        List<VisitorProfileVO> list = new ArrayList<>();
        for (Visitor visitor : result.getRecords()) {
            list.add(toProfileVO(visitor, primaryMap.get(visitor.getId())));
        }
        Page<VisitorProfileVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        out.setRecords(list);
        return out;
    }

    @Override
    public VisitorProfileDetailVO detail( Long id) {
        Visitor visitor = requireVisitor( id);
        List<VisitorIdentity> identityRows = selectIdentityRows( id);
        VisitorIdentity primary = pickPrimary(identityRows);

        VisitorProfileDetailVO vo = new VisitorProfileDetailVO();
        vo.setId(ValueFormats.id(visitor.getId()));
        vo.setVisitorCode(visitor.getVisitorCode());
        vo.setVisitorName(visitor.getVisitorName());
        vo.setUnitName(visitor.getUnitName());
        vo.setVisitorCategory(visitor.getVisitorCategory());
        vo.setVisitorStatus(visitor.getVisitorStatus());
        vo.setSource(visitor.getSource());
        vo.setMobileMasked(maskEncryptedMobile(visitor.getMobileEnc()));
        vo.setMergedIntoId(ValueFormats.id(visitor.getMergedIntoId()));
        vo.setFirstVerifiedAt(ValueFormats.dateTime(visitor.getFirstVerifiedAt()));
        vo.setAnonymizedAt(ValueFormats.dateTime(visitor.getAnonymizedAt()));
        vo.setRemark(visitor.getRemark());
        vo.setCreatedBy(ValueFormats.id(visitor.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(visitor.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(visitor.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(visitor.getUpdatedAt()));
        vo.setVersion(visitor.getVersionNo());
        if (primary != null) {
            vo.setPrimaryDocType(primary.getDocType());
            vo.setPrimaryDocMasked(docMasked(primary));
            vo.setPrimaryVerifyStatus(primary.getVerifyStatus());
        }

        List<VisitorIdentityVO> identityVos = new ArrayList<>();
        for (VisitorIdentity row : identityRows) {
            identityVos.add(toIdentityVO(row));
        }
        vo.setIdentities(identityVos);
        vo.setContacts(listContactVOs( id));
        vo.setQualifications(listQualificationVOs( id));
        return vo;
    }

    // ------------------------------------------------------------ 档案写操作

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VisitorProfileVO quickCreate(VisitorQuickCreateRequest request) {
        if (request == null) {
            throw new ServiceException("请求参数不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String visitorName = ValueFormats.requireText(request.getVisitorName(), "访客姓名", 128);
        String unitName = ValueFormats.trimToNull(request.getUnitName(), 255, "所属单位名称");
        String visitorCategory = ValueFormats.trimToNull(request.getVisitorCategory(), 24, "访客分类");
        if (visitorCategory == null) {
            visitorCategory = Visitor.CATEGORY_OTHER;
        } else if (!VISITOR_CATEGORIES.contains(visitorCategory)) {
            throw new ServiceException("访客分类不合法，仅支持 CUSTOMER/SUPPLIER/PARTNER/GOVERNMENT/OTHER");
        }
        String mobile = ValueFormats.trimToNull(request.getMobile(), 32, "手机号");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        String docType = ValueFormats.trimToNull(request.getDocType(), 32, "证件类型");
        String docNo = ValueFormats.trimToNull(request.getDocNo(), 64, "证件号");
        if ((docType == null) != (docNo == null)) {
            throw new ServiceException("证件类型与证件号必须同时填写");
        }
        String normalizedDocNo = null;
        String docHash = null;
        if (docType != null) {
            docType = docType.toUpperCase(Locale.ROOT);
            if (!VISITOR_DOC_TYPES.contains(docType)) {
                throw new ServiceException(
                        "证件类型不合法，仅支持 ID_CARD/PASSPORT/HK_MACAO_PASS/TAIWAN_PASS/OTHER");
            }
            normalizedDocNo = visitorIdentityCrypto.normalizeDocNo(docNo);
            docHash = visitorIdentityCrypto.hashDoc(docType, normalizedDocNo);
            VisitorIdentity existingIdentity = visitorIdentityMapper.selectOne(
                    Wrappers.<VisitorIdentity>lambdaQuery()
                            .eq(VisitorIdentity::getDocType, docType)
                            .eq(VisitorIdentity::getDocNoHash, docHash)
                            .last("LIMIT 1"));
            if (existingIdentity != null) {
                throw new ServiceException("该证件已存在访客档案，请从历史人员中选择");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        Visitor visitor = new Visitor();
        try {
            visitor.setVisitorCode(numberGenerator.next(Visitor.NUMBER_BUSINESS_TYPE, null));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("访客编码并发冲突，请刷新后重试");
        }
        visitor.setVisitorName(visitorName);
        visitor.setUnitName(unitName);
        visitor.setVisitorCategory(visitorCategory);
        if (mobile != null) {
            visitor.setMobileEnc(visitorIdentityCrypto.encryptSecret(mobile));
            visitor.setMobileHash(visitorIdentityCrypto.hashMobile(mobile));
        }
        visitor.setVisitorStatus(Visitor.STATUS_ACTIVE);
        visitor.setSource(Visitor.SOURCE_VERIFIED_ON_SITE);
        visitor.setFirstVerifiedAt(now);
        visitor.setRemark(remark);
        visitor.setCreatedBy(operator.getOperatorId());
        visitor.setCreatedAt(now);
        visitor.setUpdatedBy(operator.getOperatorId());
        visitor.setUpdatedAt(now);
        visitor.setVersionNo(1);
        visitor.setDelFlag("0");
        try {
            visitorMapper.insert(visitor);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("访客编码并发冲突，请刷新后重试");
        }
        VisitorIdentity identity = null;
        if (docType != null) {
            identity = new VisitorIdentity();
            identity.setVisitorId(visitor.getId());
            identity.setDocType(docType);
            identity.setDocNoEnc(visitorIdentityCrypto.encryptSecret(normalizedDocNo));
            identity.setDocNoHash(docHash);
            identity.setSaltVer(1);
            identity.setVerifyStatus(VisitorIdentity.VERIFY_VERIFIED);
            identity.setVerifyAt(now);
            identity.setVerifyChannel("MANUAL");
            identity.setVerifiedBy(operator.getOperatorId());
            identity.setIsPrimary(1);
            identity.setRemark(remark);
            identity.setCreatedBy(operator.getOperatorId());
            identity.setCreatedAt(now);
            identity.setUpdatedBy(operator.getOperatorId());
            identity.setUpdatedAt(now);
            identity.setVersionNo(1);
            identity.setDelFlag("0");
            try {
                visitorIdentityMapper.insert(identity);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("该证件正在被并发建档，请重试");
            }
        }
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("visitorCode", visitor.getVisitorCode());
        snapshot.put("visitorName", visitor.getVisitorName());
        snapshot.put("source", visitor.getSource());
        visitorAuditSupport.logBusiness(BIZ_VISITOR, visitor.getId(), "CREATE", null, snapshot,
                "快速新增访客档案", operator);
        return toProfileVO(visitor, identity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VisitorProfileUpdateRequest request) {
        OperatorContext operator = OperatorContext.current();
        Visitor current = requireVisitor( id);
        if (request.getVersion() == null || !request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String newName = null;
        if (request.getVisitorName() != null) {
            newName = ValueFormats.requireText(request.getVisitorName(), "访客姓名", 128);
        }
        String newUnitName = null;
        boolean clearUnitName = false;
        if (request.getUnitName() != null) {
            newUnitName = ValueFormats.trimToNull(request.getUnitName(), 255, "所属单位名称");
            clearUnitName = newUnitName == null;
        }
        String newCategory = null;
        if (request.getVisitorCategory() != null) {
            String candidate = request.getVisitorCategory().trim();
            if (!candidate.isEmpty()) {
                if (!VISITOR_CATEGORIES.contains(candidate)) {
                    throw new ServiceException("访客分类不合法，仅支持 CUSTOMER/SUPPLIER/PARTNER/GOVERNMENT/OTHER");
                }
                newCategory = candidate;
            }
        }
        String newRemark = null;
        boolean clearRemark = false;
        if (request.getRemark() != null) {
            newRemark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");
            clearRemark = newRemark == null;
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("visitorName", current.getVisitorName());
        before.put("unitName", current.getUnitName());
        before.put("visitorCategory", current.getVisitorCategory());
        before.put("remark", current.getRemark());

        LocalDateTime now = LocalDateTime.now();
        int rows;
        if (clearUnitName || clearRemark) {
            // updateById 忽略 null 字段：显式置空场景改用条件更新，保证字段可清空
            rows = visitorMapper.update(null, Wrappers.<Visitor>lambdaUpdate()
                    .eq(Visitor::getId, current.getId())
                    .eq(Visitor::getVersionNo, request.getVersion())
                    .set(Visitor::getVisitorName, newName != null ? newName : current.getVisitorName())
                    .set(Visitor::getUnitName, request.getUnitName() != null ? newUnitName : current.getUnitName())
                    .set(Visitor::getVisitorCategory, newCategory != null ? newCategory : current.getVisitorCategory())
                    .set(Visitor::getRemark, request.getRemark() != null ? newRemark : current.getRemark())
                    .set(Visitor::getUpdatedBy, operator.getOperatorId())
                    .set(Visitor::getUpdatedAt, now)
                    .set(Visitor::getVersionNo, request.getVersion() + 1));
        } else {
            Visitor patch = new Visitor();
            patch.setId(current.getId());
            patch.setVersionNo(request.getVersion());
            patch.setUpdatedBy(operator.getOperatorId());
            patch.setUpdatedAt(now);
            if (newName != null) {
                patch.setVisitorName(newName);
            }
            if (newUnitName != null) {
                patch.setUnitName(newUnitName);
            }
            if (newCategory != null) {
                patch.setVisitorCategory(newCategory);
            }
            if (newRemark != null) {
                patch.setRemark(newRemark);
            }
            rows = visitorMapper.updateById(patch);
        }
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("visitorName", newName != null ? newName : current.getVisitorName());
        after.put("unitName", request.getUnitName() != null ? newUnitName : current.getUnitName());
        after.put("visitorCategory", newCategory != null ? newCategory : current.getVisitorCategory());
        after.put("remark", request.getRemark() != null ? newRemark : current.getRemark());
        visitorAuditSupport.logBusiness( BIZ_VISITOR, current.getId(), "UPDATE", before, after, null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void merge( Long id, Integer version, VisitorMergeRequest request) {
        OperatorContext operator = OperatorContext.current();
        String reason = ValueFormats.requireText(request.getMergeReason(), "合并原因", 1000);
        Long targetId = ValueFormats.requireId(request.getTargetVisitorId(), "目标访客");
        Visitor source = requireVisitor( id);
        if (!Visitor.STATUS_ACTIVE.equals(source.getVisitorStatus())) {
            throw new ServiceException("当前状态不允许合并，仅有效访客档案可合并");
        }
        if (targetId.equals(id)) {
            throw new ServiceException("目标访客档案不存在或已合并");
        }
        Visitor target = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getId, targetId));
        if (target == null || !Visitor.STATUS_ACTIVE.equals(target.getVisitorStatus())) {
            throw new ServiceException("目标访客档案不存在或已合并");
        }
        if (version == null || !version.equals(source.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        LocalDateTime now = LocalDateTime.now();
        Visitor patch = new Visitor();
        patch.setId(source.getId());
        patch.setVersionNo(version);
        patch.setVisitorStatus(Visitor.STATUS_MERGED);
        patch.setMergedIntoId(targetId);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(now);
        int rows = visitorMapper.updateById(patch);
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        VisitorMergeLog mergeLog = new VisitorMergeLog();
        mergeLog.setFromVisitorId(source.getId());
        mergeLog.setToVisitorId(targetId);
        mergeLog.setMergeReason(reason);
        mergeLog.setOperatorId(operator.getOperatorId());
        mergeLog.setMergedAt(now);
        mergeLog.setCreatedAt(now);
        visitorMergeLogMapper.insert(mergeLog);

        visitorMapper.repointCheckins( source.getId(), targetId);
        visitorMapper.repointAppointments( source.getId(), targetId);
        visitorMapper.repointExceptions( source.getId(), targetId);
        visitorMapper.repointPasses( source.getId(), targetId);
        visitorMapper.repointCheckouts( source.getId(), targetId);

        auditTrail.logStatus( BIZ_VISITOR, source.getId(), "BUSINESS",
                Visitor.STATUS_ACTIVE, Visitor.STATUS_MERGED, "MERGE", operator, reason);

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("visitorStatus", source.getVisitorStatus());
        before.put("mergedIntoId", source.getMergedIntoId());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("visitorStatus", Visitor.STATUS_MERGED);
        after.put("mergedIntoId", targetId);
        after.put("mergeReason", reason);
        visitorAuditSupport.logBusiness( BIZ_VISITOR, source.getId(), "MERGE", before, after, reason, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove( Long id, Integer version) {
        OperatorContext operator = OperatorContext.current();
        Visitor current = requireVisitor( id);
        if (!Visitor.STATUS_ACTIVE.equals(current.getVisitorStatus())) {
            throw new ServiceException("当前状态不允许删除，仅有效访客档案可删除");
        }
        if (version == null || !version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        if (visitorMapper.countCheckinRefs( id) > 0) {
            throw new ServiceException("该访客已有来访记录，只能合并不能删除");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorMapper.update(null, Wrappers.<Visitor>lambdaUpdate()
                .eq(Visitor::getId, id)
                .eq(Visitor::getVersionNo, version)
                .set(Visitor::getDelFlag, "2")
                .set(Visitor::getVersionNo, version + 1)
                .set(Visitor::getUpdatedBy, operator.getOperatorId())
                .set(Visitor::getUpdatedAt, now));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("visitorCode", current.getVisitorCode());
        before.put("visitorName", current.getVisitorName());
        before.put("visitorStatus", current.getVisitorStatus());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("delFlag", "2");
        visitorAuditSupport.logBusiness( BIZ_VISITOR, id, "REMOVE", before, after, null, operator);
    }

    // ------------------------------------------------------------ 证件记录

    @Override
    public List<VisitorIdentityVO> listIdentities( Long visitorId) {
        requireVisitor( visitorId);
        List<VisitorIdentityVO> result = new ArrayList<>();
        for (VisitorIdentity row : selectIdentityRows( visitorId)) {
            result.add(toIdentityVO(row));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String revealIdentity( Long visitorId, Long identityId, String reason) {
        OperatorContext operator = OperatorContext.current();
        String text = ValueFormats.requireText(reason, "查看原因", 500);
        requireVisitor( visitorId);
        VisitorIdentity identity = visitorIdentityMapper.selectOne(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getVisitorId, visitorId)
                .eq(VisitorIdentity::getId, identityId));
        if (identity == null) {
            throw new ServiceException("证件记录不存在或已删除");
        }
        if (!StringUtils.hasText(identity.getDocNoEnc())) {
            throw new ServiceException("证件号已清除，不可恢复");
        }
        String plain = visitorIdentityCrypto.decryptSecret(identity.getDocNoEnc());
        visitorAuditSupport.logDataAccess( visitorId, VisitorDataAccessLog.DATA_IDENTITY,
                VisitorDataAccessLog.ACTION_VIEW, text, operator);
        return plain;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String revealMobile( Long visitorId, String reason) {
        OperatorContext operator = OperatorContext.current();
        String text = ValueFormats.requireText(reason, "查看原因", 500);
        Visitor visitor = requireVisitor( visitorId);
        if (!StringUtils.hasText(visitor.getMobileEnc())) {
            throw new ServiceException("未登记手机号");
        }
        String plain = visitorIdentityCrypto.decryptSecret(visitor.getMobileEnc());
        visitorAuditSupport.logDataAccess( visitorId, VisitorDataAccessLog.DATA_MOBILE,
                VisitorDataAccessLog.ACTION_VIEW, text, operator);
        return plain;
    }

    // ------------------------------------------------------------ 资质

    @Override
    public List<VisitorQualificationVO> listQualifications( Long visitorId) {
        requireVisitor( visitorId);
        return listQualificationVOs( visitorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createQualification(Long visitorId, VisitorQualificationRequest request) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        String qualType = ValueFormats.requireText(request.getQualType(), "资质类型", 32);
        String qualName = ValueFormats.requireText(request.getQualName(), "资质名称", 255);
        String qualNo = ValueFormats.trimToNull(request.getQualNo(), 128, "资质编号");
        String issuer = ValueFormats.trimToNull(request.getIssuer(), 255, "发证机构");
        LocalDate validFrom = parseDate(request.getValidFrom());
        LocalDate validTo = parseDate(request.getValidTo());
        if (validFrom != null && validTo != null && validTo.isBefore(validFrom)) {
            throw new ServiceException("有效期至不得早于有效期起");
        }
        String attachmentRefs = ValueFormats.trimToNull(request.getAttachmentRefs(), 1000, "附件引用");
        String remark = ValueFormats.trimToNull(request.getRemark(), 500, "备注");

        LocalDateTime now = LocalDateTime.now();
        VisitorQualification entity = new VisitorQualification();
        entity.setVisitorId(visitorId);
        entity.setQualType(qualType);
        entity.setQualName(qualName);
        entity.setQualNo(qualNo);
        entity.setIssuer(issuer);
        entity.setValidFrom(validFrom);
        entity.setValidTo(validTo);
        entity.setAttachmentRefs(attachmentRefs);
        entity.setStatus(VisitorQualification.STATUS_VALID);
        entity.setRemark(remark);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        visitorQualificationMapper.insert(entity);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("visitorId", visitorId);
        after.put("qualType", qualType);
        after.put("qualName", qualName);
        after.put("qualNo", qualNo);
        after.put("issuer", issuer);
        after.put("validFrom", validFrom == null ? null : validFrom.toString());
        after.put("validTo", validTo == null ? null : validTo.toString());
        after.put("status", VisitorQualification.STATUS_VALID);
        visitorAuditSupport.logBusiness( BIZ_QUALIFICATION, entity.getId(), "CREATE",
                null, after, null, operator);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateQualification(Long visitorId, Long qualificationId, VisitorQualificationRequest request) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        VisitorQualification current = requireQualification( visitorId, qualificationId);
        if (request.getVersion() == null || !request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String qualType = ValueFormats.requireText(request.getQualType(), "资质类型", 32);
        String qualName = ValueFormats.requireText(request.getQualName(), "资质名称", 255);
        String qualNo = request.getQualNo() == null ? current.getQualNo()
                : ValueFormats.trimToNull(request.getQualNo(), 128, "资质编号");
        String issuer = request.getIssuer() == null ? current.getIssuer()
                : ValueFormats.trimToNull(request.getIssuer(), 255, "发证机构");
        String attachmentRefs = request.getAttachmentRefs() == null ? current.getAttachmentRefs()
                : ValueFormats.trimToNull(request.getAttachmentRefs(), 1000, "附件引用");
        String remark = request.getRemark() == null ? current.getRemark()
                : ValueFormats.trimToNull(request.getRemark(), 500, "备注");
        LocalDate validFrom;
        if (request.getValidFrom() == null) {
            validFrom = current.getValidFrom();
        } else if (request.getValidFrom().trim().isEmpty()) {
            validFrom = null;
        } else {
            validFrom = parseDate(request.getValidFrom());
        }
        LocalDate validTo;
        if (request.getValidTo() == null) {
            validTo = current.getValidTo();
        } else if (request.getValidTo().trim().isEmpty()) {
            validTo = null;
        } else {
            validTo = parseDate(request.getValidTo());
        }
        if (validFrom != null && validTo != null && validTo.isBefore(validFrom)) {
            throw new ServiceException("有效期至不得早于有效期起");
        }

        Map<String, Object> before = qualificationSnapshot(current);
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorQualificationMapper.update(null, Wrappers.<VisitorQualification>lambdaUpdate()
                .eq(VisitorQualification::getVisitorId, visitorId)
                .eq(VisitorQualification::getId, qualificationId)
                .eq(VisitorQualification::getVersionNo, request.getVersion())
                .set(VisitorQualification::getQualType, qualType)
                .set(VisitorQualification::getQualName, qualName)
                .set(VisitorQualification::getQualNo, qualNo)
                .set(VisitorQualification::getIssuer, issuer)
                .set(VisitorQualification::getValidFrom, validFrom)
                .set(VisitorQualification::getValidTo, validTo)
                .set(VisitorQualification::getAttachmentRefs, attachmentRefs)
                .set(VisitorQualification::getRemark, remark)
                .set(VisitorQualification::getUpdatedBy, operator.getOperatorId())
                .set(VisitorQualification::getUpdatedAt, now)
                .set(VisitorQualification::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("qualType", qualType);
        after.put("qualName", qualName);
        after.put("qualNo", qualNo);
        after.put("issuer", issuer);
        after.put("validFrom", validFrom == null ? null : validFrom.toString());
        after.put("validTo", validTo == null ? null : validTo.toString());
        after.put("attachmentRefs", attachmentRefs);
        after.put("remark", remark);
        visitorAuditSupport.logBusiness( BIZ_QUALIFICATION, qualificationId, "UPDATE",
                before, after, null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeQualification( Long visitorId, Long qualificationId, Integer version) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        VisitorQualification current = requireQualification( visitorId, qualificationId);
        if (version == null || !version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorQualificationMapper.update(null, Wrappers.<VisitorQualification>lambdaUpdate()
                .eq(VisitorQualification::getVisitorId, visitorId)
                .eq(VisitorQualification::getId, qualificationId)
                .eq(VisitorQualification::getVersionNo, version)
                .set(VisitorQualification::getDelFlag, "2")
                .set(VisitorQualification::getVersionNo, version + 1)
                .set(VisitorQualification::getUpdatedBy, operator.getOperatorId())
                .set(VisitorQualification::getUpdatedAt, now));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness( BIZ_QUALIFICATION, qualificationId, "REMOVE",
                qualificationSnapshot(current), Collections.singletonMap("delFlag", "2"), null, operator);
    }

    // ------------------------------------------------------------ 单位联系人

    @Override
    public List<VisitorOrganizationContactVO> listContacts( Long visitorId) {
        requireVisitor( visitorId);
        return listContactVOs( visitorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createContact(Long visitorId, VisitorContactRequest request) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        String organizationName = ValueFormats.requireText(request.getOrganizationName(), "单位名称", 255);
        String contactName = ValueFormats.trimToNull(request.getContactName(), 128, "单位联系人");
        String contactEmail = ValueFormats.trimToNull(request.getContactEmail(), 128, "联系人邮箱");
        String relationshipDesc = ValueFormats.trimToNull(request.getRelationshipDesc(), 500, "关系说明");
        String contactMobileEnc = StringUtils.hasText(request.getContactMobile())
                ? visitorIdentityCrypto.encryptSecret(request.getContactMobile()) : null;
        boolean primary = Boolean.TRUE.equals(request.getIsPrimary());
        if (primary) {
            visitorOrganizationContactMapper.update(null, Wrappers.<VisitorOrganizationContact>lambdaUpdate()
                    .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                    .set(VisitorOrganizationContact::getIsPrimary, 0));
        }
        LocalDateTime now = LocalDateTime.now();
        VisitorOrganizationContact entity = new VisitorOrganizationContact();
        entity.setVisitorId(visitorId);
        entity.setOrganizationName(organizationName);
        entity.setContactName(contactName);
        entity.setContactMobileEnc(contactMobileEnc);
        entity.setContactEmail(contactEmail);
        entity.setRelationshipDesc(relationshipDesc);
        entity.setIsPrimary(primary ? 1 : 0);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        visitorOrganizationContactMapper.insert(entity);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("visitorId", visitorId);
        after.put("organizationName", organizationName);
        after.put("contactName", contactName);
        after.put("contactEmail", contactEmail);
        after.put("relationshipDesc", relationshipDesc);
        after.put("isPrimary", primary ? 1 : 0);
        visitorAuditSupport.logBusiness( BIZ_CONTACT, entity.getId(), "CREATE",
                null, after, null, operator);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateContact(Long visitorId, Long contactId, VisitorContactRequest request) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        VisitorOrganizationContact current = requireContact( visitorId, contactId);
        if (request.getVersion() == null || !request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String organizationName = ValueFormats.requireText(request.getOrganizationName(), "单位名称", 255);
        String contactName = request.getContactName() == null ? current.getContactName()
                : ValueFormats.trimToNull(request.getContactName(), 128, "单位联系人");
        String contactEmail = request.getContactEmail() == null ? current.getContactEmail()
                : ValueFormats.trimToNull(request.getContactEmail(), 128, "联系人邮箱");
        String relationshipDesc = request.getRelationshipDesc() == null ? current.getRelationshipDesc()
                : ValueFormats.trimToNull(request.getRelationshipDesc(), 500, "关系说明");
        String contactMobileEnc = current.getContactMobileEnc();
        if (StringUtils.hasText(request.getContactMobile())
                && !visitorIdentityCrypto.isMaskedInput(request.getContactMobile())) {
            contactMobileEnc = visitorIdentityCrypto.encryptSecret(request.getContactMobile());
        }
        Integer isPrimary;
        if (request.getIsPrimary() == null) {
            isPrimary = current.getIsPrimary();
        } else if (Boolean.TRUE.equals(request.getIsPrimary())) {
            isPrimary = 1;
            visitorOrganizationContactMapper.update(null, Wrappers.<VisitorOrganizationContact>lambdaUpdate()
                    .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                    .ne(VisitorOrganizationContact::getId, contactId)
                    .set(VisitorOrganizationContact::getIsPrimary, 0));
        } else {
            isPrimary = 0;
        }

        Map<String, Object> before = contactSnapshot(current);
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorOrganizationContactMapper.update(null, Wrappers.<VisitorOrganizationContact>lambdaUpdate()
                .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                .eq(VisitorOrganizationContact::getId, contactId)
                .eq(VisitorOrganizationContact::getVersionNo, request.getVersion())
                .set(VisitorOrganizationContact::getOrganizationName, organizationName)
                .set(VisitorOrganizationContact::getContactName, contactName)
                .set(VisitorOrganizationContact::getContactMobileEnc, contactMobileEnc)
                .set(VisitorOrganizationContact::getContactEmail, contactEmail)
                .set(VisitorOrganizationContact::getRelationshipDesc, relationshipDesc)
                .set(VisitorOrganizationContact::getIsPrimary, isPrimary)
                .set(VisitorOrganizationContact::getUpdatedBy, operator.getOperatorId())
                .set(VisitorOrganizationContact::getUpdatedAt, now)
                .set(VisitorOrganizationContact::getVersionNo, request.getVersion() + 1));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("organizationName", organizationName);
        after.put("contactName", contactName);
        after.put("contactEmail", contactEmail);
        after.put("relationshipDesc", relationshipDesc);
        after.put("isPrimary", isPrimary);
        after.put("contactMobileMasked", maskEncryptedMobile(contactMobileEnc));
        visitorAuditSupport.logBusiness( BIZ_CONTACT, contactId, "UPDATE", before, after, null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeContact( Long visitorId, Long contactId, Integer version) {
        OperatorContext operator = OperatorContext.current();
        requireVisitor( visitorId);
        VisitorOrganizationContact current = requireContact( visitorId, contactId);
        if (version == null || !version.equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = visitorOrganizationContactMapper.update(null, Wrappers.<VisitorOrganizationContact>lambdaUpdate()
                .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                .eq(VisitorOrganizationContact::getId, contactId)
                .eq(VisitorOrganizationContact::getVersionNo, version)
                .set(VisitorOrganizationContact::getDelFlag, "2")
                .set(VisitorOrganizationContact::getVersionNo, version + 1)
                .set(VisitorOrganizationContact::getUpdatedBy, operator.getOperatorId())
                .set(VisitorOrganizationContact::getUpdatedAt, now));
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        visitorAuditSupport.logBusiness( BIZ_CONTACT, contactId, "REMOVE",
                contactSnapshot(current), Collections.singletonMap("delFlag", "2"), null, operator);
    }

    // ------------------------------------------------------------ 敏感资料访问日志

    @Override
    public IPage<VisitorDataAccessLogVO> pageDataAccess(VisitorDataAccessQuery query) {
        LambdaQueryWrapper<VisitorDataAccessLog> wrapper = Wrappers.<VisitorDataAccessLog>lambdaQuery()
                .eq(query.getVisitorId() != null, VisitorDataAccessLog::getVisitorId, query.getVisitorId())
                .eq(StringUtils.hasText(query.getDataType()), VisitorDataAccessLog::getDataType,
                        trim(query.getDataType()))
                .eq(StringUtils.hasText(query.getAccessAction()), VisitorDataAccessLog::getAccessAction,
                        trim(query.getAccessAction()))
                .orderByDesc(VisitorDataAccessLog::getAccessedAt)
                .orderByDesc(VisitorDataAccessLog::getId);
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), PAGE_MAX_SIZE);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        IPage<VisitorDataAccessLog> result = visitorDataAccessLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<VisitorDataAccessLogVO> list = new ArrayList<>();
        for (VisitorDataAccessLog row : result.getRecords()) {
            list.add(toDataAccessLogVO(row));
        }
        Page<VisitorDataAccessLogVO> out = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        out.setRecords(list);
        return out;
    }

    // ------------------------------------------------------------ 内部：存在性


    private Visitor requireVisitor( Long id) {
        if (id == null) {
            throw new ServiceException("访客ID不能为空");
        }
        Visitor visitor = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery()
                .eq(Visitor::getId, id));
        if (visitor == null) {
            throw new ServiceException("访客档案不存在或已删除");
        }
        return visitor;
    }

    private VisitorQualification requireQualification( Long visitorId, Long id) {
        VisitorQualification row = visitorQualificationMapper.selectOne(Wrappers.<VisitorQualification>lambdaQuery()
                .eq(VisitorQualification::getVisitorId, visitorId)
                .eq(VisitorQualification::getId, id));
        if (row == null) {
            throw new ServiceException("资质记录不存在或已删除");
        }
        return row;
    }

    private VisitorOrganizationContact requireContact( Long visitorId, Long id) {
        VisitorOrganizationContact row = visitorOrganizationContactMapper.selectOne(
                Wrappers.<VisitorOrganizationContact>lambdaQuery()
                        .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                        .eq(VisitorOrganizationContact::getId, id));
        if (row == null) {
            throw new ServiceException("单位联系人不存在或已删除");
        }
        return row;
    }

    // ------------------------------------------------------------ 内部：查询与装配

    private List<VisitorIdentity> selectIdentityRows( Long visitorId) {
        return visitorIdentityMapper.selectList(Wrappers.<VisitorIdentity>lambdaQuery()
                .eq(VisitorIdentity::getVisitorId, visitorId)
                .orderByAsc(VisitorIdentity::getId));
    }

    /** 本页访客的主证件：优先 is_primary=1，否则取 id 最小的一条。 */
    private Map<Long, VisitorIdentity> primaryIdentities( List<Visitor> visitors) {
        if (visitors == null || visitors.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = new ArrayList<>();
        for (Visitor visitor : visitors) {
            if (visitor.getId() != null) {
                ids.add(visitor.getId());
            }
        }
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<VisitorIdentity> identities = visitorIdentityMapper.selectList(Wrappers.<VisitorIdentity>lambdaQuery()
                .in(VisitorIdentity::getVisitorId, ids)
                .orderByAsc(VisitorIdentity::getId));
        Map<Long, VisitorIdentity> chosen = new HashMap<>();
        for (VisitorIdentity identity : identities) {
            VisitorIdentity existing = chosen.get(identity.getVisitorId());
            if (existing == null) {
                chosen.put(identity.getVisitorId(), identity);
            } else if (isPrimaryIdentity(identity) && !isPrimaryIdentity(existing)) {
                chosen.put(identity.getVisitorId(), identity);
            }
        }
        return chosen;
    }

    private static VisitorIdentity pickPrimary(List<VisitorIdentity> identities) {
        if (identities == null || identities.isEmpty()) {
            return null;
        }
        VisitorIdentity fallback = null;
        for (VisitorIdentity identity : identities) {
            if (fallback == null) {
                fallback = identity;
            }
            if (isPrimaryIdentity(identity)) {
                return identity;
            }
        }
        return fallback;
    }

    private static boolean isPrimaryIdentity(VisitorIdentity identity) {
        return identity.getIsPrimary() != null && identity.getIsPrimary() == 1;
    }

    private VisitorProfileVO toProfileVO(Visitor visitor, VisitorIdentity primaryIdentity) {
        VisitorProfileVO vo = new VisitorProfileVO();
        vo.setId(ValueFormats.id(visitor.getId()));
        vo.setVisitorCode(visitor.getVisitorCode());
        vo.setVisitorName(visitor.getVisitorName());
        vo.setUnitName(visitor.getUnitName());
        vo.setVisitorCategory(visitor.getVisitorCategory());
        vo.setVisitorStatus(visitor.getVisitorStatus());
        vo.setSource(visitor.getSource());
        vo.setMobileMasked(maskEncryptedMobile(visitor.getMobileEnc()));
        vo.setMergedIntoId(ValueFormats.id(visitor.getMergedIntoId()));
        vo.setFirstVerifiedAt(ValueFormats.dateTime(visitor.getFirstVerifiedAt()));
        vo.setAnonymizedAt(ValueFormats.dateTime(visitor.getAnonymizedAt()));
        vo.setRemark(visitor.getRemark());
        vo.setCreatedBy(ValueFormats.id(visitor.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(visitor.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(visitor.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(visitor.getUpdatedAt()));
        vo.setVersion(visitor.getVersionNo());
        if (primaryIdentity != null) {
            vo.setPrimaryDocType(primaryIdentity.getDocType());
            vo.setPrimaryDocMasked(docMasked(primaryIdentity));
            vo.setPrimaryVerifyStatus(primaryIdentity.getVerifyStatus());
        }
        return vo;
    }

    private VisitorIdentityVO toIdentityVO(VisitorIdentity row) {
        VisitorIdentityVO vo = new VisitorIdentityVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setVisitorId(ValueFormats.id(row.getVisitorId()));
        vo.setDocType(row.getDocType());
        vo.setDocNoMasked(docMasked(row));
        vo.setVerifyStatus(row.getVerifyStatus());
        vo.setVerifyAt(ValueFormats.dateTime(row.getVerifyAt()));
        vo.setVerifyChannel(row.getVerifyChannel());
        vo.setVerifiedBy(ValueFormats.id(row.getVerifiedBy()));
        vo.setClearDueAt(ValueFormats.dateTime(row.getClearDueAt()));
        vo.setClearedAt(ValueFormats.dateTime(row.getClearedAt()));
        vo.setCleared(row.getClearedAt() != null);
        vo.setIsPrimary(isPrimaryIdentity(row));
        vo.setRemark(row.getRemark());
        vo.setVersion(row.getVersionNo());
        return vo;
    }

    private List<VisitorQualificationVO> listQualificationVOs( Long visitorId) {
        List<VisitorQualification> rows = visitorQualificationMapper.selectList(
                Wrappers.<VisitorQualification>lambdaQuery()
                        .eq(VisitorQualification::getVisitorId, visitorId)
                        .orderByAsc(VisitorQualification::getId));
        List<VisitorQualificationVO> result = new ArrayList<>();
        for (VisitorQualification row : rows) {
            result.add(toQualificationVO(row));
        }
        return result;
    }

    private List<VisitorOrganizationContactVO> listContactVOs( Long visitorId) {
        List<VisitorOrganizationContact> rows = visitorOrganizationContactMapper.selectList(
                Wrappers.<VisitorOrganizationContact>lambdaQuery()
                        .eq(VisitorOrganizationContact::getVisitorId, visitorId)
                        .orderByAsc(VisitorOrganizationContact::getId));
        List<VisitorOrganizationContactVO> result = new ArrayList<>();
        for (VisitorOrganizationContact row : rows) {
            result.add(toContactVO(row));
        }
        return result;
    }

    private VisitorQualificationVO toQualificationVO(VisitorQualification row) {
        VisitorQualificationVO vo = new VisitorQualificationVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setVisitorId(ValueFormats.id(row.getVisitorId()));
        vo.setQualType(row.getQualType());
        vo.setQualName(row.getQualName());
        vo.setQualNo(row.getQualNo());
        vo.setIssuer(row.getIssuer());
        vo.setValidFrom(row.getValidFrom() == null ? null : row.getValidFrom().toString());
        vo.setValidTo(row.getValidTo() == null ? null : row.getValidTo().toString());
        vo.setAttachmentRefs(row.getAttachmentRefs());
        vo.setStatus(row.getStatus());
        vo.setRemark(row.getRemark());
        vo.setCreatedBy(ValueFormats.id(row.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(row.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(row.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(row.getUpdatedAt()));
        vo.setVersion(row.getVersionNo());
        return vo;
    }

    private VisitorOrganizationContactVO toContactVO(VisitorOrganizationContact row) {
        VisitorOrganizationContactVO vo = new VisitorOrganizationContactVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setVisitorId(ValueFormats.id(row.getVisitorId()));
        vo.setOrganizationName(row.getOrganizationName());
        vo.setContactName(row.getContactName());
        vo.setContactMobileMasked(maskEncryptedMobile(row.getContactMobileEnc()));
        vo.setContactEmail(row.getContactEmail());
        vo.setRelationshipDesc(row.getRelationshipDesc());
        vo.setIsPrimary(row.getIsPrimary() != null && row.getIsPrimary() == 1);
        vo.setCreatedBy(ValueFormats.id(row.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(row.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(row.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(row.getUpdatedAt()));
        vo.setVersion(row.getVersionNo());
        return vo;
    }

    private VisitorDataAccessLogVO toDataAccessLogVO(VisitorDataAccessLog row) {
        VisitorDataAccessLogVO vo = new VisitorDataAccessLogVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setVisitorId(ValueFormats.id(row.getVisitorId()));
        vo.setDataType(row.getDataType());
        vo.setAccessAction(row.getAccessAction());
        vo.setAccessReason(row.getAccessReason());
        vo.setOperatorId(ValueFormats.id(row.getOperatorId()));
        vo.setAccessResult(row.getAccessResult());
        vo.setAccessedAt(ValueFormats.dateTime(row.getAccessedAt()));
        vo.setClientIp(row.getClientIp());
        return vo;
    }

    // ------------------------------------------------------------ 内部：掩码与快照

    private String maskEncryptedMobile(String encrypted) {
        if (!StringUtils.hasText(encrypted)) {
            return null;
        }
        String plain = visitorIdentityCrypto.decryptSecret(encrypted);
        return plain == null ? null : visitorIdentityCrypto.maskMobile(plain);
    }

    private String docMasked(VisitorIdentity identity) {
        if (identity == null) {
            return null;
        }
        if (StringUtils.hasText(identity.getDocNoEnc())) {
            String plain = visitorIdentityCrypto.decryptSecret(identity.getDocNoEnc());
            return plain == null ? null : visitorIdentityCrypto.maskDoc(plain);
        }
        if (identity.getClearedAt() != null) {
            return "已清除";
        }
        return null;
    }

    private static Map<String, Object> qualificationSnapshot(VisitorQualification row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("qualType", row.getQualType());
        map.put("qualName", row.getQualName());
        map.put("qualNo", row.getQualNo());
        map.put("issuer", row.getIssuer());
        map.put("validFrom", row.getValidFrom() == null ? null : row.getValidFrom().toString());
        map.put("validTo", row.getValidTo() == null ? null : row.getValidTo().toString());
        map.put("attachmentRefs", row.getAttachmentRefs());
        map.put("status", row.getStatus());
        map.put("remark", row.getRemark());
        return map;
    }

    private Map<String, Object> contactSnapshot(VisitorOrganizationContact row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("organizationName", row.getOrganizationName());
        map.put("contactName", row.getContactName());
        map.put("contactEmail", row.getContactEmail());
        map.put("relationshipDesc", row.getRelationshipDesc());
        map.put("isPrimary", row.getIsPrimary());
        map.put("contactMobileMasked", maskEncryptedMobile(row.getContactMobileEnc()));
        return map;
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new ServiceException("日期格式应为 yyyy-MM-dd");
        }
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
