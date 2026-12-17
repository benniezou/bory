package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportQueryProfile;
import com.bory.gad.report.run.dto.ReportQueryProfileActionRequest;
import com.bory.gad.report.run.dto.ReportQueryProfileQuery;
import com.bory.gad.report.run.dto.ReportQueryProfileUpsertRequest;
import com.bory.gad.report.run.mapper.ReportQueryProfileMapper;
import com.bory.gad.report.run.service.IReportQueryProfileService;
import com.bory.gad.report.run.vo.ReportQueryProfileVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户报表查询方案编排（gad_report_query_profile）：
 * 仅允许为本人维护（userId 必须等于当前操作人）；方案编码同公司同用户同报表唯一；
 * 同公司同用户同报表仅一个默认方案（设默认时清除同范围其他默认标志），默认方案不允许停用；
 * 仅方案所有者可修改/设默认/变更状态；可见性 PRIVATE/SHARED，SHARED 方案允许同公司其他用户查询；
 * 状态仅 ACTIVE↔INACTIVE。
 */
@Service
public class ReportQueryProfileServiceImpl implements IReportQueryProfileService {

    private static final String BIZ = ReportRunConstants.BIZ_QUERY_PROFILE;

    private final ReportQueryProfileTxService txService;

    private final ReportQueryProfileMapper profileMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportQueryProfileServiceImpl(ReportQueryProfileTxService txService,
                                         ReportQueryProfileMapper profileMapper,
                                         ReportDefinitionMapper definitionMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.profileMapper = profileMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportQueryProfileVO> page(ReportQueryProfileQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getUserId(), "用户ID");
        ReportRunSupport.checkOptionalId(query.getReportId(), "报表ID");
        String status = ReportRunSupport.normalizeOptionalOrNull(query.getProfileStatus(),
                ReportRunConstants.PROFILE_STATUSES, "方案状态");
        String visibility = ReportRunSupport.normalizeOptionalOrNull(query.getVisibility(),
                ReportRunConstants.VISIBILITIES, "可见范围");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportQueryProfile>lambdaQuery()
                .eq(ReportQueryProfile::getCompanyId, companyId)
                .and(w -> w.eq(ReportQueryProfile::getUserId, operator.getOperatorId())
                        .or().eq(ReportQueryProfile::getVisibility,
                                ReportRunConstants.VISIBILITY_SHARED))
                .eq(query.getUserId() != null, ReportQueryProfile::getUserId, query.getUserId())
                .eq(query.getReportId() != null, ReportQueryProfile::getReportId,
                        query.getReportId())
                .eq(status != null, ReportQueryProfile::getProfileStatus, status)
                .eq(visibility != null, ReportQueryProfile::getVisibility, visibility)
                .orderByDesc(ReportQueryProfile::getIsDefault)
                .orderByDesc(ReportQueryProfile::getUpdatedAt)
                .orderByDesc(ReportQueryProfile::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportQueryProfile::getProfileCode, keyword)
                    .or().like(ReportQueryProfile::getProfileName, keyword));
        }
        Page<ReportQueryProfile> page = new Page<>(pageNum, pageSize);
        IPage<ReportQueryProfile> source = profileMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportQueryProfileVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportQueryProfile> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportQueryProfileServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportQueryProfileVO detail(Long companyId, Long id) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        ReportQueryProfile profile = profileMapper.selectById(profileId);
        if (profile == null || !resolvedCompanyId.equals(profile.getCompanyId())) {
            throw new ServiceException("查询方案不存在或无权访问");
        }
        boolean mine = operator.getOperatorId().equals(profile.getUserId());
        boolean shared = ReportRunConstants.VISIBILITY_SHARED.equals(profile.getVisibility());
        if (!mine && !shared) {
            throw new ServiceException("查询方案不存在或无权访问");
        }
        return toVO(profile);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportQueryProfileUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long userId = request.getUserId() == null ? operator.getOperatorId()
                : request.getUserId();
        if (!operator.getOperatorId().equals(userId)) {
            throw new ServiceException("仅允许为本人维护查询方案");
        }
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_QUERY_PROFILE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(userId), ReportRunSupport.str(fields.reportId),
                fields.profileCode, fields.profileName, ReportRunSupport.str(fields.isDefault),
                ReportRunSupport.str(fields.filterConfig),
                ReportRunSupport.str(fields.columnConfig), ReportRunSupport.str(fields.sortConfig),
                ReportRunSupport.str(fields.groupConfig), ReportRunSupport.str(fields.chartConfig),
                fields.visibility, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(companyId, userId, fields.reportId, fields.profileCode, null);
        ReportQueryProfile profile = new ReportQueryProfile();
        profile.setCompanyId(companyId);
        profile.setUserId(userId);
        applyFields(profile, fields);
        return String.valueOf(txService.create(profile, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportQueryProfileUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_QUERY_PROFILE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_UPDATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(profileId), ReportRunSupport.str(fields.reportId),
                fields.profileCode, fields.profileName, ReportRunSupport.str(fields.isDefault),
                ReportRunSupport.str(fields.filterConfig),
                ReportRunSupport.str(fields.columnConfig), ReportRunSupport.str(fields.sortConfig),
                ReportRunSupport.str(fields.groupConfig), ReportRunSupport.str(fields.chartConfig),
                fields.visibility, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportQueryProfile current = requireOwned(companyId, profileId, operator);
        if (!fields.profileCode.equals(current.getProfileCode())) {
            throw new ServiceException("查询方案编码不允许修改");
        }
        if (ReportRunConstants.PROFILE_STATUS_INACTIVE.equals(current.getProfileStatus())
                && fields.isDefault == 1) {
            throw new ServiceException("已停用(INACTIVE)的查询方案不允许设为默认方案");
        }
        requireCodeUnique(companyId, current.getUserId(), fields.reportId, fields.profileCode,
                profileId);
        ReportQueryProfile patch = new ReportQueryProfile();
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void setDefault(Long companyId, Long id, ReportQueryProfileActionRequest request,
                           String rawKey) {
        ReportQueryProfileActionRequest req = request == null
                ? new ReportQueryProfileActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(companyId, req.getCompanyId()));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_QUERY_PROFILE_DEFAULT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_SET_DEFAULT, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(profileId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportQueryProfile current = requireOwned(resolvedCompanyId, profileId, operator);
        if (ReportRunConstants.PROFILE_STATUS_INACTIVE.equals(current.getProfileStatus())) {
            throw new ServiceException("已停用(INACTIVE)的查询方案不允许设为默认方案");
        }
        if (current.getIsDefault() != null && current.getIsDefault() == 1) {
            throw new ServiceException("该查询方案已是默认方案，无需重复设置");
        }
        txService.setDefault(current, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportQueryProfileActionRequest request,
                             String rawKey) {
        ReportQueryProfileActionRequest req = request == null
                ? new ReportQueryProfileActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(companyId, req.getCompanyId()));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long profileId = ValueFormats.requireId(id, "查询方案ID");
        String target = ReportRunSupport.normalizeRequired(req.getStatus(),
                ReportRunConstants.PROFILE_STATUSES, "目标状态");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_QUERY_PROFILE_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_STATUS, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(profileId), target, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportQueryProfile current = requireOwned(resolvedCompanyId, profileId, operator);
        if (target.equals(current.getProfileStatus())) {
            throw new ServiceException("查询方案当前已处于 " + target + " 状态，无需重复操作");
        }
        if (ReportRunConstants.PROFILE_STATUS_INACTIVE.equals(target)
                && current.getIsDefault() != null && current.getIsDefault() == 1) {
            throw new ServiceException("默认查询方案不允许停用，请先设置其他默认方案");
        }
        txService.changeStatus(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportQueryProfile requireOwned(Long companyId, Long profileId,
                                            OperatorContext operator) {
        ReportQueryProfile current = profileMapper.selectById(profileId);
        if (current == null || !companyId.equals(current.getCompanyId())) {
            throw new ServiceException("查询方案不存在或无权访问");
        }
        if (current.getUserId() == null
                || !current.getUserId().equals(operator.getOperatorId())) {
            throw new ServiceException("仅方案所有者可操作查询方案");
        }
        return current;
    }

    private void validateReport(Long companyId, Long reportId) {
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null
                && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
    }

    private void requireCodeUnique(Long companyId, Long userId, Long reportId, String profileCode,
                                   Long excludeId) {
        var wrapper = Wrappers.<ReportQueryProfile>lambdaQuery()
                .eq(ReportQueryProfile::getCompanyId, companyId)
                .eq(ReportQueryProfile::getUserId, userId)
                .eq(ReportQueryProfile::getReportId, reportId)
                .eq(ReportQueryProfile::getProfileCode, profileCode)
                .ne(excludeId != null, ReportQueryProfile::getId, excludeId);
        Long count = profileMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("查询方案编码已存在");
        }
    }

    private static Fields normalizeFields(ReportQueryProfileUpsertRequest request) {
        Fields fields = new Fields();
        fields.reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        fields.profileCode = ValueFormats.requireText(request.getProfileCode(), "方案编码",
                ReportRunConstants.CODE_MAX_LEN);
        fields.profileName = ValueFormats.requireText(request.getProfileName(), "方案名称",
                ReportRunConstants.NAME_MAX_LEN);
        fields.isDefault = ReportRunSupport.flag(request.getIsDefault(), 0, "默认标志");
        fields.filterConfig = ReportRunSupport.normalizeJsonOrNull(request.getFilterConfig(),
                ReportRunConstants.JSON_MAX_LEN, "筛选配置");
        fields.columnConfig = ReportRunSupport.normalizeJsonOrNull(request.getColumnConfig(),
                ReportRunConstants.JSON_MAX_LEN, "列配置");
        fields.sortConfig = ReportRunSupport.normalizeJsonOrNull(request.getSortConfig(),
                ReportRunConstants.JSON_MAX_LEN, "排序配置");
        fields.groupConfig = ReportRunSupport.normalizeJsonOrNull(request.getGroupConfig(),
                ReportRunConstants.JSON_MAX_LEN, "分组配置");
        fields.chartConfig = ReportRunSupport.normalizeJsonOrNull(request.getChartConfig(),
                ReportRunConstants.JSON_MAX_LEN, "图表配置");
        String visibility = ReportRunSupport.normalizeOptionalOrNull(request.getVisibility(),
                ReportRunConstants.VISIBILITIES, "可见范围");
        fields.visibility = visibility == null ? ReportRunConstants.VISIBILITY_PRIVATE
                : visibility;
        return fields;
    }

    private static void applyFields(ReportQueryProfile profile, Fields fields) {
        profile.setReportId(fields.reportId);
        profile.setProfileCode(fields.profileCode);
        profile.setProfileName(fields.profileName);
        profile.setIsDefault(fields.isDefault);
        profile.setFilterConfig(fields.filterConfig);
        profile.setColumnConfig(fields.columnConfig);
        profile.setSortConfig(fields.sortConfig);
        profile.setGroupConfig(fields.groupConfig);
        profile.setChartConfig(fields.chartConfig);
        profile.setVisibility(fields.visibility);
    }

    private static ReportQueryProfileVO toVO(ReportQueryProfile profile) {
        ReportQueryProfileVO vo = new ReportQueryProfileVO();
        vo.setId(ValueFormats.id(profile.getId()));
        vo.setCompanyId(ValueFormats.id(profile.getCompanyId()));
        vo.setUserId(ValueFormats.id(profile.getUserId()));
        vo.setReportId(ValueFormats.id(profile.getReportId()));
        vo.setProfileCode(profile.getProfileCode());
        vo.setProfileName(profile.getProfileName());
        vo.setIsDefault(profile.getIsDefault());
        vo.setFilterConfig(profile.getFilterConfig());
        vo.setColumnConfig(profile.getColumnConfig());
        vo.setSortConfig(profile.getSortConfig());
        vo.setGroupConfig(profile.getGroupConfig());
        vo.setChartConfig(profile.getChartConfig());
        vo.setVisibility(profile.getVisibility());
        vo.setProfileStatus(profile.getProfileStatus());
        vo.setCreatedAt(ReportRunSupport.dateTime(profile.getCreatedAt()));
        vo.setUpdatedAt(ReportRunSupport.dateTime(profile.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long reportId;
        private String profileCode;
        private String profileName;
        private int isDefault;
        private String filterConfig;
        private String columnConfig;
        private String sortConfig;
        private String groupConfig;
        private String chartConfig;
        private String visibility;
    }
}
