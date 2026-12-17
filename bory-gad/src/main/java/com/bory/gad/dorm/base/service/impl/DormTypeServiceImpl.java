package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormType;
import com.bory.gad.dorm.base.dto.DormTypeQuery;
import com.bory.gad.dorm.base.dto.DormTypeStatusRequest;
import com.bory.gad.dorm.base.dto.DormTypeUpsertRequest;
import com.bory.gad.dorm.base.mapper.DormTypeMapper;
import com.bory.gad.dorm.base.service.IDormTypeService;
import com.bory.gad.dorm.base.service.impl.DormTypeTxService;
import com.bory.gad.dorm.base.vo.DormTypeVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** 宿舍类型档案编排：编码用户录入且公司内唯一，枚举/容量/长度校验，ACTIVE↔INACTIVE 流转与公司隔离。 */
@Service
public class DormTypeServiceImpl implements IDormTypeService {

    private static final String BIZ = DormBaseConstants.BIZ_TYPE;

    private final DormTypeTxService txService;

    private final DormTypeMapper typeMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DormTypeServiceImpl(DormTypeTxService txService, DormTypeMapper typeMapper,
                               IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.typeMapper = typeMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormTypeVO> page(DormTypeQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormSupport.requireCompany(query.getCompanyId());
        long pageNum = DormSupport.pageNum(query.getPageNum());
        long pageSize = DormSupport.pageSize(query.getPageSize());
        Page<DormType> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormType>lambdaQuery()
                .eq(DormType::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getGenderPolicy()), DormType::getGenderPolicy,
                        DormSupport.normalizeOptionalOrNull(query.getGenderPolicy(),
                                DormBaseConstants.GENDER_POLICIES, "性别策略"))
                .eq(StringUtils.hasText(query.getStatus()), DormType::getStatus,
                        DormSupport.normalizeOptionalOrNull(query.getStatus(),
                                DormBaseConstants.ACTIVE_INACTIVE_STATUSES, "宿舍类型状态"))
                .orderByDesc(DormType::getCreatedAt)
                .orderByDesc(DormType::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(DormType::getTypeCode, keyword)
                    .or().like(DormType::getTypeName, keyword));
        }
        IPage<DormType> source = typeMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormTypeVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<DormType> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormTypeVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        Long typeId = ValueFormats.requireId(id, "宿舍类型ID");
        return toVO(requireAccessible(resolvedCompanyId, typeId));
    }

    @Override
    public String create(DormTypeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_CREATE, companyId, null, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(companyId, fields.typeCode, null);
        DormType type = new DormType();
        type.setCompanyId(companyId);
        type.setTypeCode(fields.typeCode);
        type.setTypeName(fields.typeName);
        type.setTypeDescription(fields.typeDescription);
        type.setGenderPolicy(fields.genderPolicy);
        type.setDefaultCapacity(fields.defaultCapacity);
        type.setApplicableEmployeeType(fields.applicableEmployeeType);
        type.setSortOrder(fields.sortOrder);
        type.setStatus(DormBaseConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(type, reason, operator, key, fingerprint));
    }

    @Override
    public void update(DormTypeUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long typeId = ValueFormats.requireId(request.getId(), "宿舍类型ID");
        Fields fields = normalizeFields(request);
        String reason = DormSupport.reasonOrDefault(request.getChangeReason(),
                DormBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(DormBaseConstants.ACTION_UPDATE, companyId, typeId, fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormType current = requireAccessible(companyId, typeId);
        requireUniqueCode(companyId, fields.typeCode, typeId);
        DormType patch = new DormType();
        patch.setTypeCode(fields.typeCode);
        patch.setTypeName(fields.typeName);
        patch.setTypeDescription(fields.typeDescription);
        patch.setGenderPolicy(fields.genderPolicy);
        patch.setDefaultCapacity(fields.defaultCapacity);
        patch.setApplicableEmployeeType(fields.applicableEmployeeType);
        patch.setSortOrder(fields.sortOrder);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, DormTypeStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = DormSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long typeId = ValueFormats.requireId(id, "宿舍类型ID");
        String targetStatus = DormSupport.normalizeRequired(
                DormSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                DormBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = DormSupport.reasonOrDefault(
                DormSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                DormBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DormBaseConstants.ACTION_STATUS,
                DormSupport.str(resolvedCompanyId), DormSupport.str(typeId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        DormType current = requireAccessible(resolvedCompanyId, typeId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("宿舍类型状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!DormBaseConstants.canTransitActiveInactive(current.getStatus(), targetStatus)) {
            throw new ServiceException("宿舍类型状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.transition(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private DormType requireAccessible(Long companyId, Long typeId) {
        DormType type = typeMapper.selectById(typeId);
        if (type == null || !companyId.equals(type.getCompanyId())) {
            throw new ServiceException("宿舍类型不存在或无权访问");
        }
        return type;
    }

    private void requireUniqueCode(Long companyId, String typeCode, Long excludeId) {
        Long count = typeMapper.selectCount(Wrappers.<DormType>lambdaQuery()
                .eq(DormType::getCompanyId, companyId)
                .eq(DormType::getTypeCode, typeCode)
                .ne(excludeId != null, DormType::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("宿舍类型编码已存在");
        }
    }

    private static Fields normalizeFields(DormTypeUpsertRequest request) {
        Fields fields = new Fields();
        fields.typeCode = ValueFormats.requireText(request.getTypeCode(), "宿舍类型编码",
                DormBaseConstants.CODE_MAX_LEN);
        fields.typeName = ValueFormats.requireText(request.getTypeName(), "宿舍类型名称",
                DormBaseConstants.NAME_MAX_LEN);
        fields.typeDescription = ValueFormats.trimToNull(request.getTypeDescription(),
                DormBaseConstants.TYPE_DESC_MAX_LEN, "类型说明");
        String genderPolicy = DormSupport.trimToNull(request.getGenderPolicy());
        fields.genderPolicy = genderPolicy == null ? DormBaseConstants.GENDER_UNRESTRICTED
                : DormSupport.normalizeRequired(genderPolicy, DormBaseConstants.GENDER_POLICIES, "性别策略");
        fields.defaultCapacity = request.getDefaultCapacity();
        if (fields.defaultCapacity != null && fields.defaultCapacity < DormBaseConstants.MIN_CAPACITY) {
            throw new ServiceException("默认容纳人数必须大于等于 " + DormBaseConstants.MIN_CAPACITY);
        }
        fields.applicableEmployeeType = ValueFormats.trimToNull(request.getApplicableEmployeeType(),
                DormBaseConstants.EMPLOYEE_TYPE_MAX_LEN, "适用员工类型");
        fields.sortOrder = DormSupport.integerNotNegative(request.getSortOrder(), 0, "排序号");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long typeId, Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, DormSupport.str(companyId),
                DormSupport.str(typeId), fields.typeCode, fields.typeName, fields.typeDescription,
                fields.genderPolicy, DormSupport.str(fields.defaultCapacity), fields.applicableEmployeeType,
                DormSupport.str(fields.sortOrder), reason));
    }

    private DormTypeVO toVO(DormType type) {
        DormTypeVO vo = new DormTypeVO();
        vo.setId(ValueFormats.id(type.getId()));
        vo.setCompanyId(ValueFormats.id(type.getCompanyId()));
        vo.setTypeCode(type.getTypeCode());
        vo.setTypeName(type.getTypeName());
        vo.setTypeDescription(type.getTypeDescription());
        vo.setGenderPolicy(type.getGenderPolicy());
        vo.setDefaultCapacity(type.getDefaultCapacity());
        vo.setApplicableEmployeeType(type.getApplicableEmployeeType());
        vo.setStatus(type.getStatus());
        vo.setSortOrder(type.getSortOrder());
        vo.setCreatedAt(ValueFormats.dateTime(type.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(type.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String typeCode;
        private String typeName;
        private String typeDescription;
        private String genderPolicy;
        private Integer defaultCapacity;
        private String applicableEmployeeType;
        private Integer sortOrder;
    }
}
