package com.bory.gad.affair.history.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.domain.AffairFile;
import com.bory.gad.affair.history.dto.AffairFileBindRequest;
import com.bory.gad.affair.history.dto.AffairFileUnbindRequest;
import com.bory.gad.affair.history.mapper.AffairFileMapper;
import com.bory.gad.affair.history.service.IAffairFileService;
import com.bory.gad.affair.history.vo.AffairFileVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政事务档案附件关联编排（gad_admin_affair_file）。
 *
 * <p>绑定：同业务对象同附件唯一，已 ACTIVE 拒绝重复绑定；已解绑（INACTIVE）再次绑定复用原记录重新激活。
 * 解绑：仅 ACTIVE 可解绑，逻辑置 INACTIVE。列表仅返回 ACTIVE，封面优先。
 */
@Service
public class AffairFileServiceImpl implements IAffairFileService {

    private static final String BIZ_FILE = AffairHistoryConstants.BIZ_FILE;

    private final AffairHistoryTxService txService;

    private final AffairFileMapper fileMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public AffairFileServiceImpl(AffairHistoryTxService txService, AffairFileMapper fileMapper,
                                 IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.fileMapper = fileMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public List<AffairFileVO> list(Long companyId, String businessType, Long businessId) {
        Long company = requireCompany(companyId);
        String type = normalizeBusinessType(businessType);
        Long bizId = ValueFormats.requireId(businessId, "业务ID");
        List<AffairFile> files = fileMapper.selectList(Wrappers.<AffairFile>lambdaQuery()
                .eq(AffairFile::getCompanyId, company)
                .eq(AffairFile::getBusinessType, type)
                .eq(AffairFile::getBusinessId, bizId)
                .eq(AffairFile::getRelationStatus, AffairHistoryConstants.RELATION_ACTIVE)
                .orderByDesc(AffairFile::getIsCover)
                .orderByAsc(AffairFile::getId));
        if (files == null) {
            return new ArrayList<>();
        }
        return files.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public String bind(AffairFileBindRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String businessType = normalizeBusinessType(request.getBusinessType());
        Long businessId = ValueFormats.requireId(request.getBusinessId(), "业务ID");
        Long fileRelationId = ValueFormats.requireId(request.getFileRelationId(), "附件关系ID");
        String fileCategory = normalizeFileCategory(request.getFileCategory());
        int isCover = normalizeIsCover(request.getIsCover());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_FILE, AffairHistoryConstants.ACTION_BIND,
                str(companyId), businessType, str(businessId), str(fileRelationId), fileCategory,
                String.valueOf(isCover)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_FILE, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        AffairFile existing = findExisting(companyId, businessType, businessId, fileRelationId);
        if (existing != null && AffairHistoryConstants.RELATION_ACTIVE.equals(existing.getRelationStatus())) {
            throw new ServiceException("附件已绑定，请勿重复绑定");
        }
        AffairFile target = new AffairFile();
        target.setCompanyId(companyId);
        target.setBusinessType(businessType);
        target.setBusinessId(businessId);
        target.setFileRelationId(fileRelationId);
        target.setFileCategory(fileCategory);
        target.setIsCover(isCover);
        target.setRelationStatus(AffairHistoryConstants.RELATION_ACTIVE);
        target.setCreatedBy(operator.getOperatorId());
        if (existing != null) {
            txService.reactivateFile(companyId, existing.getId(), target, operator, key, fingerprint);
            return String.valueOf(existing.getId());
        }
        return String.valueOf(txService.createFile(target, operator, key, fingerprint));
    }

    @Override
    public void unbind(AffairFileUnbindRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String businessType = normalizeBusinessType(request.getBusinessType());
        Long businessId = ValueFormats.requireId(request.getBusinessId(), "业务ID");
        Long fileRelationId = ValueFormats.requireId(request.getFileRelationId(), "附件关系ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_FILE, AffairHistoryConstants.ACTION_UNBIND,
                str(companyId), businessType, str(businessId), str(fileRelationId)));
        if (idempotencyGuard.findReplayResult(BIZ_FILE, key, fingerprint) != null) {
            return;
        }
        AffairFile existing = findExisting(companyId, businessType, businessId, fileRelationId);
        if (existing == null || !AffairHistoryConstants.RELATION_ACTIVE.equals(existing.getRelationStatus())) {
            throw new ServiceException("附件关联不存在或已解绑");
        }
        txService.unbindFile(companyId, existing.getId(), operator, key, fingerprint);
    }

    private AffairFile findExisting(Long companyId, String businessType, Long businessId, Long fileRelationId) {
        return fileMapper.selectOne(Wrappers.<AffairFile>lambdaQuery()
                .eq(AffairFile::getCompanyId, companyId)
                .eq(AffairFile::getBusinessType, businessType)
                .eq(AffairFile::getBusinessId, businessId)
                .eq(AffairFile::getFileRelationId, fileRelationId)
                .last("LIMIT 1"));
    }

    private AffairFileVO toVO(AffairFile file) {
        AffairFileVO vo = new AffairFileVO();
        vo.setId(ValueFormats.id(file.getId()));
        vo.setCompanyId(ValueFormats.id(file.getCompanyId()));
        vo.setBusinessType(file.getBusinessType());
        vo.setBusinessId(ValueFormats.id(file.getBusinessId()));
        vo.setFileRelationId(ValueFormats.id(file.getFileRelationId()));
        vo.setFileCategory(file.getFileCategory());
        vo.setIsCover(file.getIsCover());
        vo.setRelationStatus(file.getRelationStatus());
        vo.setCreatedBy(ValueFormats.id(file.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(file.getCreatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String normalizeBusinessType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("业务类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!AffairHistoryConstants.BUSINESS_TYPES.contains(normalized)) {
            throw new ServiceException("业务类型不正确，仅支持 SERVICE/MAIL/SEAL/INSPECTION/LOST_FOUND/CLAIM/OTHER");
        }
        return normalized;
    }

    private static String normalizeFileCategory(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("附件分类不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!AffairHistoryConstants.FILE_CATEGORIES.contains(normalized)) {
            throw new ServiceException("附件分类不正确，仅支持 APPLICATION/PROOF/PHOTO/REPORT/CONTRACT/OTHER");
        }
        return normalized;
    }

    private static int normalizeIsCover(Integer value) {
        if (value == null) {
            return 0;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException("是否封面只能为 0 或 1");
        }
        return value;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
