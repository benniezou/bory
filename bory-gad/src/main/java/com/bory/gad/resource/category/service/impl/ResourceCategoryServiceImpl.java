package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryLifecycle;
import com.bory.gad.resource.category.domain.ResourceCategoryVersion;
import com.bory.gad.resource.category.dto.ResourceCategoryQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRollbackRequest;
import com.bory.gad.resource.category.dto.ResourceCategoryUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryLifecycleMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryVersionMapper;
import com.bory.gad.resource.category.service.IResourceCategoryService;
import com.bory.gad.resource.category.vo.ResourceCategoryLifecycleVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVersionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 办公资源分类配置编排（gad_resource_category / version / lifecycle）。
 *
 * <p>分类编码全局唯一，最多五级；GROUP 级公司为空，COMPANY 级必须落在当前操作人可写公司内。
 * 新建/修改/启停/回退均推进版本号并写入版本快照与生命周期记录；回退只生成新版本，不覆盖历史。
 */
@Service
public class ResourceCategoryServiceImpl implements IResourceCategoryService {

    private static final String BIZ = ResourceCategoryTxService.BIZ;

    private final ResourceCategoryTxService txService;

    private final ResourceCategoryMapper categoryMapper;

    private final ResourceCategoryVersionMapper versionMapper;

    private final ResourceCategoryLifecycleMapper lifecycleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceCategoryServiceImpl(ResourceCategoryTxService txService,
                                       ResourceCategoryMapper categoryMapper,
                                       ResourceCategoryVersionMapper versionMapper,
                                       ResourceCategoryLifecycleMapper lifecycleMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.versionMapper = versionMapper;
        this.lifecycleMapper = lifecycleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceCategoryVO> page(ResourceCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceCategory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceCategory>lambdaQuery()
                .eq(StringUtils.hasText(query.getScopeType()), ResourceCategory::getScopeType,
                        ResourceSupport.upperOrNull(query.getScopeType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceCategory::getStatus,
                        ResourceSupport.upperOrNull(query.getStatus()))
                .eq(query.getParentId() != null, ResourceCategory::getParentId, query.getParentId())
                .orderByAsc(ResourceCategory::getSortOrder)
                .orderByAsc(ResourceCategory::getId);
        if (query.getCompanyId() != null) {
            Long companyId = query.getCompanyId();
            wrapper.and(w -> w.eq(ResourceCategory::getScopeType, ResourceCategoryConstants.SCOPE_GROUP)
                    .or().eq(ResourceCategory::getCompanyId, companyId));
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ResourceCategory::getCategoryCode, kw)
                    .or().like(ResourceCategory::getCategoryName, kw));
        }
        IPage<ResourceCategory> source = categoryMapper.selectPage(page, wrapper);
        Page<ResourceCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceCategoryVO detail(Long companyId, Long id) {
        return toVO(requireAccessible(companyId, id, false));
    }

    @Override
    public List<ResourceCategoryVersionVO> versions(Long companyId, Long id) {
        ResourceCategory category = requireAccessible(companyId, id, false);
        List<ResourceCategoryVersion> rows = versionMapper.selectList(
                Wrappers.<ResourceCategoryVersion>lambdaQuery()
                        .eq(ResourceCategoryVersion::getCategoryId, category.getId())
                        .orderByDesc(ResourceCategoryVersion::getVersionNo));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toVersionVO).collect(Collectors.toList());
    }

    @Override
    public List<ResourceCategoryLifecycleVO> lifecycle(Long companyId, Long id) {
        ResourceCategory category = requireAccessible(companyId, id, false);
        List<ResourceCategoryLifecycle> rows = lifecycleMapper.selectList(
                Wrappers.<ResourceCategoryLifecycle>lambdaQuery()
                        .eq(ResourceCategoryLifecycle::getCategoryId, category.getId())
                        .orderByDesc(ResourceCategoryLifecycle::getVersionNo)
                        .orderByDesc(ResourceCategoryLifecycle::getId));
        return rows == null ? new ArrayList<>()
                : rows.stream().map(this::toLifecycleVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ResourceCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ResourceSupport.normalizeScopeType(request.getScopeType(),
                ResourceCategoryConstants.SCOPE_TYPES);
        Long companyId = resolveCompany(operator, scopeType, request.getCompanyId());
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                ResourceCategoryConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                ResourceCategoryConstants.NAME_MAX_LEN);
        List<String> modes = normalizeModes(request.getManagementModes(), request.getDefaultMode());
        String defaultMode = normalizeDefaultMode(request.getDefaultMode(), modes);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceCategoryConstants.DESCRIPTION_MAX_LEN, "分类说明");
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        Long parentId = normalizeParentId(request.getParentId());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceCategoryConstants.ACTION_CREATE,
                ResourceSupport.str(parentId), code, name, ResourceSupport.toJson(modes),
                ResourceSupport.str(defaultMode), ResourceSupport.str(description), scopeType,
                ResourceSupport.str(companyId), ResourceSupport.str(sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(code, null);
        ParentInfo parentInfo = resolveParent(parentId, null, companyId);
        ResourceCategory category = new ResourceCategory();
        category.setParentId(parentId);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setCategoryLevel(parentInfo.level);
        category.setCategoryPath(buildPath(parentInfo.basePath, code));
        category.setManagementModes(ResourceSupport.toJson(modes));
        category.setDefaultMode(defaultMode);
        category.setDescription(description);
        category.setScopeType(scopeType);
        category.setCompanyId(companyId);
        category.setStatus(ResourceCategoryConstants.STATUS_DRAFT);
        category.setVersionNo(1);
        category.setSortOrder(sortOrder);
        category.setCreatedBy(operator.getOperatorId());
        category.setUpdatedBy(operator.getOperatorId());
        ResourceCategoryVersion version = buildVersion(category, 1,
                ResourceCategoryConstants.DEFAULT_CREATE_REASON, parentId, category.getCategoryPath());
        ResourceCategoryLifecycle lifecycle = buildLifecycle(ResourceCategoryConstants.ACTION_CREATE,
                null, ResourceCategoryConstants.STATUS_DRAFT, null,
                ResourceCategoryConstants.DEFAULT_CREATE_REASON);
        return String.valueOf(txService.create(category, version, lifecycle, operator, key, fingerprint));
    }

    @Override
    public void update(ResourceCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long id = ValueFormats.requireId(request.getId(), "资源分类ID");
        String scopeType = ResourceSupport.normalizeScopeType(request.getScopeType(),
                ResourceCategoryConstants.SCOPE_TYPES);
        Long companyId = resolveCompany(operator, scopeType, request.getCompanyId());
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                ResourceCategoryConstants.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                ResourceCategoryConstants.NAME_MAX_LEN);
        List<String> modes = normalizeModes(request.getManagementModes(), request.getDefaultMode());
        String defaultMode = normalizeDefaultMode(request.getDefaultMode(), modes);
        String description = ValueFormats.trimToNull(request.getDescription(),
                ResourceCategoryConstants.DESCRIPTION_MAX_LEN, "分类说明");
        int sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        Long parentId = normalizeParentId(request.getParentId());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ResourceCategoryConstants.ACTION_UPDATE,
                ResourceSupport.str(id), ResourceSupport.str(parentId), code, name,
                ResourceSupport.toJson(modes), ResourceSupport.str(defaultMode),
                ResourceSupport.str(description), scopeType, ResourceSupport.str(companyId),
                ResourceSupport.str(sortOrder)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategory current = categoryMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
            if (!current.getCompanyId().equals(companyId)) {
                throw new ServiceException("资源分类所属公司不允许修改");
            }
        }
        if (ResourceCategoryConstants.STATUS_DISABLED.equals(current.getStatus())) {
            throw new ServiceException("已停用的资源分类不可修改，当前状态：" + current.getStatus());
        }
        if (current.getParentId() != null && !current.getParentId().equals(parentId)) {
            Long childCount = categoryMapper.selectCount(Wrappers.<ResourceCategory>lambdaQuery()
                    .eq(ResourceCategory::getParentId, current.getId()));
            if (childCount != null && childCount > 0L) {
                throw new ServiceException("存在子分类不允许调整上级");
            }
        }
        requireCodeUnique(code, current.getId());
        ParentInfo parentInfo = resolveParent(parentId, current.getId(), companyId);
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        String path = buildPath(parentInfo.basePath, code);
        ResourceCategory patch = new ResourceCategory();
        patch.setId(current.getId());
        patch.setParentId(parentId);
        patch.setCategoryCode(code);
        patch.setCategoryName(name);
        patch.setCategoryLevel(parentInfo.level);
        patch.setCategoryPath(path);
        patch.setManagementModes(ResourceSupport.toJson(modes));
        patch.setDefaultMode(defaultMode);
        patch.setDescription(description);
        patch.setScopeType(scopeType);
        patch.setCompanyId(companyId);
        patch.setStatus(current.getStatus());
        patch.setVersionNo(newVersion);
        patch.setSortOrder(sortOrder);
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceCategoryVersion version = buildVersion(patch, newVersion,
                ResourceCategoryConstants.DEFAULT_UPDATE_REASON, parentId, path);
        txService.update(current, patch, version, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ResourceStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(id, "资源分类ID");
        String target = ResourceSupport.normalizeStatus(
                ResourceSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                ResourceCategoryConstants.CATEGORY_STATUSES, "资源分类目标状态");
        String reason = ValueFormats.trimToNull(
                ResourceSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                ResourceCategoryConstants.REASON_MAX_LEN, "变更原因");
        String impactSnapshot = ResourceSupport.normalizeJsonOrNull(request.getImpactSnapshot(),
                "影响范围分析");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "STATUS",
                ResourceSupport.str(companyId), ResourceSupport.str(categoryId), target,
                ResourceSupport.str(reason), ResourceSupport.str(impactSnapshot)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategory current = requireAccessible(companyId, categoryId, true);
        String from = current.getStatus();
        if (target.equals(from)) {
            throw new ServiceException("资源分类状态不能从 " + from + " 变更为 " + target);
        }
        String actionCode;
        String defaultReason;
        if (ResourceCategoryConstants.STATUS_DRAFT.equals(from)
                && ResourceCategoryConstants.STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceCategoryConstants.ACTION_ACTIVATE;
            defaultReason = "启用分类";
        } else if (ResourceCategoryConstants.STATUS_ACTIVE.equals(from)
                && ResourceCategoryConstants.STATUS_DISABLED.equals(target)) {
            actionCode = ResourceCategoryConstants.ACTION_DISABLE;
            defaultReason = "停用分类";
        } else if (ResourceCategoryConstants.STATUS_DISABLED.equals(from)
                && ResourceCategoryConstants.STATUS_ACTIVE.equals(target)) {
            actionCode = ResourceCategoryConstants.ACTION_REACTIVATE;
            defaultReason = "重新启用分类";
        } else {
            throw new ServiceException("资源分类状态不允许从 " + from + " 变更为 " + target);
        }
        String actionReason = reason == null ? defaultReason : reason;
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        ResourceCategory patch = new ResourceCategory();
        patch.setId(current.getId());
        patch.setStatus(target);
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceCategory snapshotSource = copyForSnapshot(current);
        snapshotSource.setStatus(target);
        snapshotSource.setVersionNo(newVersion);
        ResourceCategoryVersion version = buildVersion(snapshotSource, newVersion, actionReason,
                current.getParentId(), current.getCategoryPath());
        ResourceCategoryLifecycle lifecycle = buildLifecycle(actionCode, from, target,
                impactSnapshot, actionReason);
        txService.transition(current, patch, version, lifecycle, actionCode, operator, key, fingerprint);
    }

    @Override
    public void rollback(Long companyId, Long id, ResourceCategoryRollbackRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(id, "资源分类ID");
        Integer targetVersionNo = request.getTargetVersionNo();
        if (targetVersionNo == null || targetVersionNo <= 0) {
            throw new ServiceException("回退目标版本号不能为空");
        }
        String actionReason = ValueFormats.requireText(request.getActionReason(), "回退原因",
                ResourceCategoryConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ResourceCategoryConstants.ACTION_ROLLBACK, ResourceSupport.str(companyId),
                ResourceSupport.str(categoryId), ResourceSupport.str(targetVersionNo), actionReason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceCategory current = requireAccessible(companyId, categoryId, true);
        int currentVersion = current.getVersionNo() == null ? 0 : current.getVersionNo();
        if (targetVersionNo == currentVersion) {
            throw new ServiceException("回退目标版本不能是当前版本");
        }
        if (targetVersionNo > currentVersion) {
            throw new ServiceException("回退目标版本不存在");
        }
        ResourceCategoryVersion target = versionMapper.selectOne(
                Wrappers.<ResourceCategoryVersion>lambdaQuery()
                        .eq(ResourceCategoryVersion::getCategoryId, current.getId())
                        .eq(ResourceCategoryVersion::getVersionNo, targetVersionNo)
                        .last("LIMIT 1"));
        if (target == null) {
            throw new ServiceException("分类版本不存在或无权访问");
        }
        Map<String, Object> snapshot = ResourceSupport.parseJsonMap(target.getConfigSnapshot(),
                "分类版本快照");
        String restoredName = ValueFormats.requireText(ResourceSupport.mapText(snapshot, "categoryName"),
                "分类名称", ResourceCategoryConstants.NAME_MAX_LEN);
        String restoredDescription = ValueFormats.trimToNull(ResourceSupport.mapText(snapshot, "description"),
                ResourceCategoryConstants.DESCRIPTION_MAX_LEN, "分类说明");
        List<String> restoredModes = ResourceSupport.mapStringList(snapshot, "managementModes",
                "分类版本快照管理形态");
        String restoredDefaultMode = ResourceSupport.upperOrNull(
                ResourceSupport.mapText(snapshot, "defaultMode"));
        if (restoredDefaultMode != null && !restoredModes.contains(restoredDefaultMode)) {
            throw new ServiceException("回退快照中的默认管理形态必须包含在允许形态中");
        }
        String restoredScope = ResourceSupport.normalizeScopeType(
                ResourceSupport.mapText(snapshot, "scopeType"), ResourceCategoryConstants.SCOPE_TYPES);
        Long restoredCompanyId = ResourceSupport.mapLong(snapshot, "companyId");
        if (ResourceCategoryConstants.SCOPE_GROUP.equals(restoredScope)) {
            restoredCompanyId = null;
        } else {
            if (restoredCompanyId == null || restoredCompanyId <= 0L) {
                throw new ServiceException("回退快照中的公司级分类缺少公司ID");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), restoredCompanyId);
        }
        if (current.getCompanyId() != null && !current.getCompanyId().equals(restoredCompanyId)) {
            throw new ServiceException("资源分类所属公司不允许修改");
        }
        Integer restoredSortOrder = ResourceSupport.mapInteger(snapshot, "sortOrder");
        int sortOrder = restoredSortOrder == null
                ? (current.getSortOrder() == null ? 0 : current.getSortOrder()) : restoredSortOrder;
        int newVersion = ValueFormats.nextVersion(current.getVersionNo());
        String modesJson = ResourceSupport.toJson(restoredModes);
        ResourceCategory patch = new ResourceCategory();
        patch.setId(current.getId());
        patch.setCategoryName(restoredName);
        patch.setManagementModes(modesJson);
        patch.setDefaultMode(restoredDefaultMode);
        patch.setDescription(restoredDescription);
        patch.setScopeType(restoredScope);
        patch.setCompanyId(restoredCompanyId);
        patch.setSortOrder(sortOrder);
        patch.setStatus(current.getStatus());
        patch.setVersionNo(newVersion);
        patch.setUpdatedBy(operator.getOperatorId());
        ResourceCategory snapshotSource = copyForSnapshot(current);
        snapshotSource.setCategoryName(restoredName);
        snapshotSource.setManagementModes(modesJson);
        snapshotSource.setDefaultMode(restoredDefaultMode);
        snapshotSource.setDescription(restoredDescription);
        snapshotSource.setScopeType(restoredScope);
        snapshotSource.setCompanyId(restoredCompanyId);
        snapshotSource.setSortOrder(sortOrder);
        snapshotSource.setVersionNo(newVersion);
        ResourceCategoryVersion version = buildVersion(snapshotSource, newVersion, actionReason,
                current.getParentId(), current.getCategoryPath());
        ResourceCategoryLifecycle lifecycle = buildLifecycle(ResourceCategoryConstants.ACTION_ROLLBACK,
                current.getStatus(), current.getStatus(), null, actionReason);
        txService.rollback(current, patch, version, lifecycle, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceCategory requireAccessible(Long companyId, Long id, boolean write) {
        Long categoryId = ValueFormats.requireId(id, "资源分类ID");
        ResourceCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("资源分类不存在或无权访问");
        }
        if (category.getCompanyId() != null) {
            if (companyId == null || companyId <= 0L) {
                throw new ServiceException("缺少公司ID");
            }
            if (!category.getCompanyId().equals(companyId)) {
                throw new ServiceException("资源分类不存在或无权访问");
            }
            if (write) {
                OperatorContext operator = OperatorContext.current();
                companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
            }
        }
        return category;
    }

    private Long resolveCompany(OperatorContext operator, String scopeType, Long rawCompanyId) {
        if (ResourceCategoryConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        if (rawCompanyId == null || rawCompanyId <= 0L) {
            throw new ServiceException("公司级分类必须指定公司ID");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), rawCompanyId);
        return rawCompanyId;
    }

    private static List<String> normalizeModes(List<String> modes, String defaultMode) {
        List<String> normalized = ResourceSupport.normalizeManagementModes(modes);
        String mode = ResourceSupport.upperOrNull(defaultMode);
        if (mode != null && !normalized.contains(mode)) {
            throw new ServiceException("默认管理形态必须包含在允许形态中");
        }
        return normalized;
    }

    private static String normalizeDefaultMode(String defaultMode, List<String> modes) {
        String mode = ResourceSupport.upperOrNull(defaultMode);
        if (mode != null && !modes.contains(mode)) {
            throw new ServiceException("默认管理形态必须包含在允许形态中");
        }
        return mode;
    }

    private static Long normalizeParentId(Long parentId) {
        if (parentId == null) {
            return null;
        }
        if (parentId <= 0L) {
            throw new ServiceException("父分类ID格式不正确");
        }
        return parentId;
    }

    private void requireCodeUnique(String code, Long excludeId) {
        var wrapper = Wrappers.<ResourceCategory>lambdaQuery()
                .eq(ResourceCategory::getCategoryCode, code);
        if (excludeId != null) {
            wrapper.ne(ResourceCategory::getId, excludeId);
        }
        Long count = categoryMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private ParentInfo resolveParent(Long parentId, Long currentId, Long companyId) {
        if (parentId == null) {
            return new ParentInfo(1, null);
        }
        if (currentId != null && currentId.equals(parentId)) {
            throw new ServiceException("父分类不能是当前分类自身");
        }
        ResourceCategory parent = categoryMapper.selectById(parentId);
        if (parent == null) {
            throw new ServiceException("父分类不存在");
        }
        if (currentId != null) {
            assertNoCycle(parent, currentId);
        }
        int parentLevel = parent.getCategoryLevel() == null ? 0 : parent.getCategoryLevel();
        int level = parentLevel + 1;
        if (level > ResourceCategoryConstants.MAX_LEVEL) {
            throw new ServiceException("分类层级不能超过" + ResourceCategoryConstants.MAX_LEVEL + "级");
        }
        if (parent.getCompanyId() != null
                && (companyId == null || !parent.getCompanyId().equals(companyId))) {
            throw new ServiceException("子分类所属公司必须与父分类一致");
        }
        String parentPath = ResourceSupport.trimToNull(parent.getCategoryPath());
        if (parentPath == null) {
            parentPath = ResourceCategoryConstants.PATH_SEPARATOR + parent.getCategoryCode();
        }
        return new ParentInfo(level, parentPath);
    }

    private void assertNoCycle(ResourceCategory parent, Long currentId) {
        ResourceCategory node = parent;
        int guard = 0;
        while (node != null && guard < 100) {
            if (node.getId() != null && node.getId().equals(currentId)) {
                throw new ServiceException("父分类不能是当前分类的下级分类");
            }
            Long nextId = node.getParentId();
            if (nextId == null) {
                return;
            }
            node = categoryMapper.selectById(nextId);
            guard++;
        }
    }

    private static String buildPath(String parentBasePath, String code) {
        String base = parentBasePath == null ? "" : parentBasePath.trim();
        if (base.isEmpty()) {
            return ResourceCategoryConstants.PATH_SEPARATOR + code;
        }
        while (base.endsWith(ResourceCategoryConstants.PATH_SEPARATOR)) {
            base = base.substring(0, base.length() - 1);
        }
        return base + ResourceCategoryConstants.PATH_SEPARATOR + code;
    }

    private static ResourceCategory copyForSnapshot(ResourceCategory source) {
        ResourceCategory copy = new ResourceCategory();
        copy.setId(source.getId());
        copy.setParentId(source.getParentId());
        copy.setCategoryCode(source.getCategoryCode());
        copy.setCategoryName(source.getCategoryName());
        copy.setCategoryLevel(source.getCategoryLevel());
        copy.setCategoryPath(source.getCategoryPath());
        copy.setManagementModes(source.getManagementModes());
        copy.setDefaultMode(source.getDefaultMode());
        copy.setDescription(source.getDescription());
        copy.setScopeType(source.getScopeType());
        copy.setCompanyId(source.getCompanyId());
        copy.setStatus(source.getStatus());
        copy.setVersionNo(source.getVersionNo());
        copy.setSortOrder(source.getSortOrder());
        return copy;
    }

    private ResourceCategoryVersion buildVersion(ResourceCategory category, int versionNo, String changeReason,
                                                 Long parentId, String categoryPath) {
        ResourceCategoryVersion version = new ResourceCategoryVersion();
        version.setVersionNo(versionNo);
        version.setParentId(parentId);
        version.setCategoryPath(categoryPath);
        version.setConfigSnapshot(snapshotJson(category));
        version.setChangeReason(changeReason);
        return version;
    }

    private static String snapshotJson(ResourceCategory category) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("parentId", category.getParentId());
        snapshot.put("categoryCode", category.getCategoryCode());
        snapshot.put("categoryName", category.getCategoryName());
        snapshot.put("categoryLevel", category.getCategoryLevel());
        snapshot.put("categoryPath", category.getCategoryPath());
        snapshot.put("managementModes",
                ResourceSupport.parseStringList(category.getManagementModes(), "管理形态配置"));
        snapshot.put("defaultMode", category.getDefaultMode());
        snapshot.put("description", category.getDescription());
        snapshot.put("scopeType", category.getScopeType());
        snapshot.put("companyId", category.getCompanyId());
        snapshot.put("status", category.getStatus());
        snapshot.put("versionNo", category.getVersionNo());
        snapshot.put("sortOrder", category.getSortOrder());
        return ResourceSupport.toJson(snapshot);
    }

    private static ResourceCategoryLifecycle buildLifecycle(String actionType, String beforeStatus,
                                                            String afterStatus, String impactSnapshot,
                                                            String actionReason) {
        ResourceCategoryLifecycle lifecycle = new ResourceCategoryLifecycle();
        lifecycle.setActionType(actionType);
        lifecycle.setBeforeStatus(beforeStatus);
        lifecycle.setAfterStatus(afterStatus);
        lifecycle.setImpactSnapshot(impactSnapshot);
        lifecycle.setActionReason(actionReason);
        return lifecycle;
    }

    private ResourceCategoryVO toVO(ResourceCategory category) {
        ResourceCategoryVO vo = new ResourceCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setCategoryLevel(category.getCategoryLevel());
        vo.setCategoryPath(category.getCategoryPath());
        vo.setManagementModes(category.getManagementModes());
        vo.setDefaultMode(category.getDefaultMode());
        vo.setDescription(category.getDescription());
        vo.setScopeType(category.getScopeType());
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setStatus(category.getStatus());
        vo.setVersionNo(category.getVersionNo());
        vo.setSortOrder(category.getSortOrder());
        vo.setCreatedBy(ValueFormats.id(category.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(category.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(category.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private ResourceCategoryVersionVO toVersionVO(ResourceCategoryVersion version) {
        ResourceCategoryVersionVO vo = new ResourceCategoryVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setCategoryId(ValueFormats.id(version.getCategoryId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setParentId(ValueFormats.id(version.getParentId()));
        vo.setCategoryPath(version.getCategoryPath());
        vo.setConfigSnapshot(version.getConfigSnapshot());
        vo.setChangeReason(version.getChangeReason());
        vo.setOperatorId(ValueFormats.id(version.getOperatorId()));
        vo.setOperatedAt(ValueFormats.dateTime(version.getOperatedAt()));
        vo.setEffectiveAt(ValueFormats.dateTime(version.getEffectiveAt()));
        vo.setCreatedAt(ValueFormats.dateTime(version.getCreatedAt()));
        return vo;
    }

    private ResourceCategoryLifecycleVO toLifecycleVO(ResourceCategoryLifecycle lifecycle) {
        ResourceCategoryLifecycleVO vo = new ResourceCategoryLifecycleVO();
        vo.setId(ValueFormats.id(lifecycle.getId()));
        vo.setCategoryId(ValueFormats.id(lifecycle.getCategoryId()));
        vo.setVersionNo(lifecycle.getVersionNo());
        vo.setActionType(lifecycle.getActionType());
        vo.setBeforeStatus(lifecycle.getBeforeStatus());
        vo.setAfterStatus(lifecycle.getAfterStatus());
        vo.setImpactSnapshot(lifecycle.getImpactSnapshot());
        vo.setActionReason(lifecycle.getActionReason());
        vo.setOperatorId(ValueFormats.id(lifecycle.getOperatorId()));
        vo.setReviewerId(ValueFormats.id(lifecycle.getReviewerId()));
        vo.setReviewedAt(ValueFormats.dateTime(lifecycle.getReviewedAt()));
        vo.setReviewResult(lifecycle.getReviewResult());
        vo.setEffectiveAt(ValueFormats.dateTime(lifecycle.getEffectiveAt()));
        vo.setCreatedAt(ValueFormats.dateTime(lifecycle.getCreatedAt()));
        return vo;
    }

    private static final class ParentInfo {
        private final int level;
        private final String basePath;

        private ParentInfo(int level, String basePath) {
            this.level = level;
            this.basePath = basePath;
        }
    }
}
