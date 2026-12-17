package com.bory.gad.resource.exchange.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceQueryProfile;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileQuery;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileUpsertRequest;
import com.bory.gad.resource.exchange.mapper.ResourceQueryProfileMapper;
import com.bory.gad.resource.exchange.service.IResourceQueryProfileService;
import com.bory.gad.resource.exchange.vo.ResourceQueryProfileVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 办公资源个人查询方案服务：方案新增/编辑/删除、默认方案切换与同员工方案编码唯一性校验。
 */
@Service
public class ResourceQueryProfileServiceImpl implements IResourceQueryProfileService {

    private static final String BIZ = ExchangeConstants.BIZ_QUERY_PROFILE;

    private final ResourceQueryProfileTxService txService;

    private final ResourceQueryProfileMapper profileMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceQueryProfileServiceImpl(ResourceQueryProfileTxService txService,
                                           ResourceQueryProfileMapper profileMapper,
                                           IdempotencyGuard idempotencyGuard,
                                           CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.profileMapper = profileMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceQueryProfileVO> page(ResourceQueryProfileQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExchangeSupport.requireCompany(query.getCompanyId());
        if (query.getEmployeeId() != null) {
            ValueFormats.requireId(query.getEmployeeId(), "所属员工ID");
        }
        Integer isDefault = query.getIsDefault() == null ? null
                : ExchangeSupport.normalizeFlag(query.getIsDefault(), 0, "是否默认方案");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceQueryProfile> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceQueryProfile>lambdaQuery()
                .eq(ResourceQueryProfile::getCompanyId, companyId)
                .eq(query.getEmployeeId() != null, ResourceQueryProfile::getEmployeeId, query.getEmployeeId())
                .eq(isDefault != null, ResourceQueryProfile::getIsDefault, isDefault)
                .orderByDesc(ResourceQueryProfile::getIsDefault)
                .orderByDesc(ResourceQueryProfile::getUpdatedAt)
                .orderByDesc(ResourceQueryProfile::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceQueryProfile::getProfileCode, kw)
                    .or().like(ResourceQueryProfile::getProfileName, kw));
        }
        IPage<ResourceQueryProfile> source = profileMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceQueryProfileVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceQueryProfileVO detail(Long companyId, Long id) {
        ResourceQueryProfile profile = requireAccessible(companyId, id, false);
        return toVO(profile);
    }

    // ------------------------------------------------------------ 新增 / 编辑 / 删除 / 设为默认

    @Override
    public String create(ResourceQueryProfileUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExchangeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long employeeId = request.getEmployeeId() == null ? operator.getOperatorId()
                : ValueFormats.requireId(request.getEmployeeId(), "所属员工ID");
        String profileCode = ValueFormats.requireText(request.getProfileCode(), "方案编码",
                ExchangeConstants.PROFILE_CODE_MAX_LEN);
        String profileName = ValueFormats.requireText(request.getProfileName(), "方案名称",
                ExchangeConstants.PROFILE_NAME_MAX_LEN);
        String queryConfig = ExchangeSupport.requireJson(request.getQueryConfig(), "查询条件配置");
        String columnConfig = ExchangeSupport.normalizeJsonOrNull(request.getColumnConfig(), "显示列配置");
        String sortConfig = ExchangeSupport.normalizeJsonOrNull(request.getSortConfig(), "排序配置");
        int isDefault = ExchangeSupport.normalizeFlag(request.getIsDefault(), 0, "是否默认方案");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_CREATE,
                ExchangeSupport.str(companyId), ExchangeSupport.str(employeeId), profileCode, profileName,
                queryConfig, columnConfig, sortConfig, ExchangeSupport.str(isDefault)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Long existing = profileMapper.selectCount(Wrappers.<ResourceQueryProfile>lambdaQuery()
                .eq(ResourceQueryProfile::getCompanyId, companyId)
                .eq(ResourceQueryProfile::getEmployeeId, employeeId)
                .eq(ResourceQueryProfile::getProfileCode, profileCode));
        if (existing != null && existing > 0L) {
            throw new ServiceException("方案编码已存在");
        }
        ResourceQueryProfile profile = new ResourceQueryProfile();
        profile.setCompanyId(companyId);
        profile.setEmployeeId(employeeId);
        profile.setProfileCode(profileCode);
        profile.setProfileName(profileName);
        profile.setQueryConfig(queryConfig);
        profile.setColumnConfig(columnConfig);
        profile.setSortConfig(sortConfig);
        profile.setIsDefault(isDefault);
        return String.valueOf(txService.create(profile, isDefault, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ResourceQueryProfileUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        Long companyId = ExchangeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long requestedEmployeeId = request.getEmployeeId() == null ? null
                : ValueFormats.requireId(request.getEmployeeId(), "所属员工ID");
        String profileCode = ValueFormats.requireText(request.getProfileCode(), "方案编码",
                ExchangeConstants.PROFILE_CODE_MAX_LEN);
        String profileName = ValueFormats.requireText(request.getProfileName(), "方案名称",
                ExchangeConstants.PROFILE_NAME_MAX_LEN);
        String queryConfig = ExchangeSupport.requireJson(request.getQueryConfig(), "查询条件配置");
        String columnConfig = ExchangeSupport.normalizeJsonOrNull(request.getColumnConfig(), "显示列配置");
        String sortConfig = ExchangeSupport.normalizeJsonOrNull(request.getSortConfig(), "排序配置");
        int isDefault = ExchangeSupport.normalizeFlag(request.getIsDefault(), 0, "是否默认方案");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_UPDATE,
                ExchangeSupport.str(profileId), ExchangeSupport.str(companyId),
                ExchangeSupport.str(requestedEmployeeId), profileCode, profileName,
                queryConfig, columnConfig, sortConfig, ExchangeSupport.str(isDefault)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceQueryProfile current = requireAccessible(companyId, profileId, true);
        Long employeeId = requestedEmployeeId == null ? current.getEmployeeId() : requestedEmployeeId;
        Long duplicate = profileMapper.selectCount(Wrappers.<ResourceQueryProfile>lambdaQuery()
                .eq(ResourceQueryProfile::getCompanyId, companyId)
                .eq(ResourceQueryProfile::getEmployeeId, employeeId)
                .eq(ResourceQueryProfile::getProfileCode, profileCode)
                .ne(ResourceQueryProfile::getId, profileId));
        if (duplicate != null && duplicate > 0L) {
            throw new ServiceException("方案编码已存在");
        }
        ResourceQueryProfile patch = new ResourceQueryProfile();
        patch.setCompanyId(companyId);
        patch.setEmployeeId(employeeId);
        patch.setProfileCode(profileCode);
        patch.setProfileName(profileName);
        patch.setQueryConfig(queryConfig);
        patch.setColumnConfig(columnConfig);
        patch.setSortConfig(sortConfig);
        patch.setIsDefault(isDefault);
        txService.update(current, patch, isDefault, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_DELETE,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(profileId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceQueryProfile current = requireAccessible(resolvedCompanyId, profileId, true);
        txService.delete(current, operator, key, fingerprint);
    }

    @Override
    public void setDefault(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_SET_DEFAULT,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(profileId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceQueryProfile current = requireAccessible(resolvedCompanyId, profileId, true);
        txService.setDefault(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceQueryProfile requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        ResourceQueryProfile profile = profileMapper.selectById(profileId);
        if (profile == null || !resolvedCompanyId.equals(profile.getCompanyId())) {
            throw new ServiceException("查询方案不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return profile;
    }

    private ResourceQueryProfileVO toVO(ResourceQueryProfile profile) {
        ResourceQueryProfileVO vo = new ResourceQueryProfileVO();
        vo.setId(ValueFormats.id(profile.getId()));
        vo.setCompanyId(ValueFormats.id(profile.getCompanyId()));
        vo.setEmployeeId(ValueFormats.id(profile.getEmployeeId()));
        vo.setProfileCode(profile.getProfileCode());
        vo.setProfileName(profile.getProfileName());
        vo.setQueryConfig(profile.getQueryConfig());
        vo.setColumnConfig(profile.getColumnConfig());
        vo.setSortConfig(profile.getSortConfig());
        vo.setIsDefault(profile.getIsDefault());
        vo.setCreatedAt(ValueFormats.dateTime(profile.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(profile.getUpdatedAt()));
        return vo;
    }
}
