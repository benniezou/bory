package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.dto.SealQuery;
import com.bory.gad.affair.seal.dto.SealUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.service.ISealService;
import com.bory.gad.affair.seal.vo.SealVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 印章档案编排（gad_seal）。
 *
 * <p>新建默认 DRAFT；仅 DRAFT/ACTIVE/SUSPENDED 可修改档案信息；
 * 状态流转：DRAFT → ACTIVE ⇄ SUSPENDED；ACTIVE → LOST；ACTIVE/SUSPENDED/LOST → CLOSED/DESTROYED。
 * 进入 ACTIVE 补写启用日期，进入 CLOSED/DESTROYED 补写停用日期。印章编码同公司唯一。
 */
@Service
public class SealServiceImpl implements ISealService {

    private static final String BIZ = SealTxService.BIZ;

    private final SealTxService txService;

    private final SealMapper sealMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public SealServiceImpl(SealTxService txService, SealMapper sealMapper,
                           IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.sealMapper = sealMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<SealVO> page(SealQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<Seal> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<Seal>lambdaQuery()
                .eq(Seal::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getSealType()), Seal::getSealType, upperOrNull(query.getSealType()))
                .eq(StringUtils.hasText(query.getSealStatus()), Seal::getSealStatus,
                        upperOrNull(query.getSealStatus()))
                .eq(query.getCustodianEmployeeId() != null, Seal::getCustodianEmployeeId,
                        query.getCustodianEmployeeId())
                .orderByDesc(Seal::getCreatedAt)
                .orderByDesc(Seal::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(Seal::getSealCode, kw).or().like(Seal::getSealName, kw));
        }
        IPage<Seal> source = sealMapper.selectPage(page, wrapper);
        Page<SealVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public SealVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireSeal(company, id));
    }

    @Override
    public String create(SealUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SealConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Seal seal = new Seal();
        seal.setCompanyId(companyId);
        applySealFields(seal, request);
        assertSealCodeUnique(companyId, seal.getSealCode(), null);
        seal.setSealStatus(SealConstants.STATUS_DRAFT);
        seal.setCreatedBy(operator.getOperatorId());
        return String.valueOf(txService.create(seal, operator, key, fingerprint));
    }

    @Override
    public void update(SealUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少印章档案ID");
        }
        String fingerprint = upsertFingerprint(SealConstants.ACTION_UPDATE, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Seal current = requireSeal(companyId, request.getId());
        if (!SealConstants.EDITABLE_STATUSES.contains(current.getSealStatus())) {
            throw new ServiceException("当前状态不可修改印章档案，当前状态：" + current.getSealStatus());
        }
        Seal patch = new Seal();
        patch.setId(current.getId());
        applySealFields(patch, request);
        assertSealCodeUnique(companyId, patch.getSealCode(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyIdRaw, Long id, String targetStatus, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long sealId = ValueFormats.requireId(id, "印章档案ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeTargetStatus(targetStatus);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SealConstants.ACTION_STATUS,
                str(companyId), str(sealId), target));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Seal current = requireSeal(companyId, sealId);
        String fromStatus = current.getSealStatus();
        if (!allowedTargets(fromStatus).contains(target)) {
            throw new ServiceException("印章状态不能从 " + fromStatus + " 变更为 " + target);
        }
        LocalDateTime now = LocalDateTime.now();
        Seal patch = new Seal();
        patch.setSealStatus(target);
        patch.setUpdatedAt(now);
        if (SealConstants.STATUS_ACTIVE.equals(target) && current.getEnabledDate() == null) {
            patch.setEnabledDate(LocalDate.now());
        }
        if (SealConstants.DISABLED_STATUSES.contains(target) && current.getDisabledDate() == null) {
            patch.setDisabledDate(LocalDate.now());
        }
        txService.transition(companyId, sealId, fromStatus, patch, SealConstants.ACTION_STATUS,
                null, operator, key, fingerprint);
    }

    private static List<String> allowedTargets(String status) {
        if (SealConstants.STATUS_DRAFT.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_ACTIVE);
        }
        if (SealConstants.STATUS_ACTIVE.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_SUSPENDED, SealConstants.STATUS_LOST,
                    SealConstants.STATUS_CLOSED, SealConstants.STATUS_DESTROYED);
        }
        if (SealConstants.STATUS_SUSPENDED.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_ACTIVE, SealConstants.STATUS_CLOSED,
                    SealConstants.STATUS_DESTROYED);
        }
        if (SealConstants.STATUS_LOST.equals(status)) {
            return Arrays.asList(SealConstants.STATUS_CLOSED, SealConstants.STATUS_DESTROYED);
        }
        return new ArrayList<>();
    }

    private void applySealFields(Seal target, SealUpsertRequest request) {
        target.setSealCode(ValueFormats.requireText(request.getSealCode(), "印章编码", 64));
        target.setSealName(ValueFormats.requireText(request.getSealName(), "印章名称", 128));
        target.setSealType(normalizeSealType(request.getSealType()));
        target.setSealNumber(ValueFormats.trimToNull(request.getSealNumber(), 128, "印章编号"));
        target.setApplicableScope(ValueFormats.trimToNull(request.getApplicableScope(), 1000, "适用范围"));
        target.setCustodianEmployeeId(ValueFormats.requireId(request.getCustodianEmployeeId(), "保管人员工ID"));
        target.setCustodianName(ValueFormats.requireText(request.getCustodianName(), "保管人姓名", 128));
        target.setStorageLocationId(request.getStorageLocationId());
        target.setImageFileRelationId(request.getImageFileRelationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private void assertSealCodeUnique(Long companyId, String sealCode, Long excludeId) {
        var wrapper = Wrappers.<Seal>lambdaQuery()
                .eq(Seal::getCompanyId, companyId)
                .eq(Seal::getSealCode, sealCode);
        if (excludeId != null) {
            wrapper.ne(Seal::getId, excludeId);
        }
        Long count = sealMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("印章编码已存在");
        }
    }

    private Seal requireSeal(Long companyId, Long id) {
        Long sealId = ValueFormats.requireId(id, "印章档案ID");
        Seal seal = txService.selectInCompany(companyId, sealId);
        if (seal == null) {
            throw new ServiceException("印章档案不存在或无权访问");
        }
        return seal;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, SealUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                trim(request.getSealCode()), trim(request.getSealName()), trim(request.getSealType()),
                str(request.getSealNumber()), str(request.getApplicableScope()),
                str(request.getCustodianEmployeeId()), str(request.getCustodianName()),
                str(request.getStorageLocationId()), str(request.getImageFileRelationId()),
                str(request.getRemark())));
    }

    private SealVO toVO(Seal seal) {
        SealVO vo = new SealVO();
        vo.setId(ValueFormats.id(seal.getId()));
        vo.setCompanyId(ValueFormats.id(seal.getCompanyId()));
        vo.setSealCode(seal.getSealCode());
        vo.setSealName(seal.getSealName());
        vo.setSealType(seal.getSealType());
        vo.setSealNumber(seal.getSealNumber());
        vo.setApplicableScope(seal.getApplicableScope());
        vo.setCustodianEmployeeId(ValueFormats.id(seal.getCustodianEmployeeId()));
        vo.setCustodianName(seal.getCustodianName());
        vo.setStorageLocationId(ValueFormats.id(seal.getStorageLocationId()));
        vo.setEnabledDate(seal.getEnabledDate() == null ? null : seal.getEnabledDate().toString());
        vo.setDisabledDate(seal.getDisabledDate() == null ? null : seal.getDisabledDate().toString());
        vo.setSealStatus(seal.getSealStatus());
        vo.setImageFileRelationId(ValueFormats.id(seal.getImageFileRelationId()));
        vo.setRemark(seal.getRemark());
        vo.setCreatedBy(ValueFormats.id(seal.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(seal.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(seal.getUpdatedAt()));
        return vo;
    }

    private static String normalizeSealType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("印章类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!SealConstants.SEAL_TYPES.contains(normalized)) {
            throw new ServiceException("印章类型不正确，仅支持 COMPANY/CONTRACT/FINANCE/LEGAL/DEPARTMENT/OTHER");
        }
        return normalized;
    }

    private static String normalizeTargetStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("目标状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!SealConstants.SEAL_STATUSES.contains(normalized)) {
            throw new ServiceException("目标印章状态不正确，仅支持 DRAFT/ACTIVE/SUSPENDED/LOST/DESTROYED/CLOSED");
        }
        return normalized;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
