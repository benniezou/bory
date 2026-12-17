package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.dto.ReportCategoryQuery;
import com.bory.gad.report.catalog.dto.ReportCategoryStatusRequest;
import com.bory.gad.report.catalog.dto.ReportCategoryUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportCategoryMapper;
import com.bory.gad.report.catalog.service.IReportCategoryService;
import com.bory.gad.report.catalog.vo.ReportCategoryVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 报表分类编排（gad_report_category）。
 *
 * <p>company_id 为空表示集团公共分类；分类编码在同一归属范围（同公司或集团公共，company_id IS NULL 应用层查重）唯一；
 * 父分类须与当前分类同公司范围，层级与路径由服务端生成，禁止成环；状态 ACTIVE↔INACTIVE；不物理删除。
 */
@Service
public class ReportCategoryServiceImpl implements IReportCategoryService {

    private static final String BIZ = ReportCatalogConstants.BUSINESS_TYPE_CATEGORY;

    private final ReportCategoryTxService txService;

    private final ReportCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportCategoryServiceImpl(ReportCategoryTxService txService,
                                     ReportCategoryMapper categoryMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportCategoryVO> page(ReportCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportCatalogSupport.requireCompany(query.getCompanyId());
        String scopeType = ReportCatalogSupport.normalizeOptionalOrNull(query.getScopeType(),
                ReportCatalogConstants.SCOPE_TYPES, "分类归属范围");
        String status = ReportCatalogSupport.normalizeOptionalOrNull(query.getStatus(),
                ReportCatalogConstants.BINARY_STATUSES, "分类状态");
        ReportCatalogSupport.checkOptionalId(query.getParentId(), "父分类ID");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportCategory>lambdaQuery()
                .and(w -> w.eq(ReportCategory::getCompanyId, companyId)
                        .or().isNull(ReportCategory::getCompanyId))
                .eq(status != null, ReportCategory::getStatus, status)
                .eq(query.getParentId() != null, ReportCategory::getParentId, query.getParentId())
                .orderByAsc(ReportCategory::getSortOrder)
                .orderByAsc(ReportCategory::getId);
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            wrapper.isNull(ReportCategory::getCompanyId);
        } else if (ReportCatalogConstants.SCOPE_COMPANY.equals(scopeType)) {
            wrapper.eq(ReportCategory::getCompanyId, companyId);
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportCategory::getCategoryCode, keyword)
                    .or().like(ReportCategory::getCategoryName, keyword));
        }
        Page<ReportCategory> page = new Page<>(pageNum, pageSize);
        IPage<ReportCategory> source = categoryMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportCategory> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportCategoryVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportCatalogSupport.requireCompany(companyId);
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        ReportCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
        if (category.getCompanyId() != null && !category.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
        return toVO(category);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "分类归属范围");
        Long companyId = resolveWriteCompany(scopeType, request.getCompanyId(), operator);
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        int sortOrder = ReportCatalogSupport.nonNegativeInt(request.getSortOrder(), 0, "排序");
        String remark = ValueFormats.trimToNull(request.getRemark(), ReportCatalogSupport.REMARK_MAX_LEN,
                "备注");
        Long parentId = normalizeParentId(request.getParentId());
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_CREATE, scopeType, ReportCatalogSupport.str(companyId),
                ReportCatalogSupport.str(parentId), code, name, ReportCatalogSupport.str(sortOrder),
                ReportCatalogSupport.str(remark), ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(code, companyId, null);
        ParentInfo parentInfo = resolveParent(parentId, null, companyId, code);
        ReportCategory category = new ReportCategory();
        category.setCompanyId(companyId);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setParentId(parentId);
        category.setCategoryPath(parentInfo.path);
        category.setCategoryLevel(parentInfo.level);
        category.setSortOrder(sortOrder);
        category.setStatus(ReportCatalogConstants.STATUS_ACTIVE);
        category.setRemark(remark);
        return String.valueOf(txService.create(category, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        String scopeType = ReportCatalogSupport.normalizeScopeType(request.getScopeType(),
                request.getCompanyId(), "分类归属范围");
        Long requestedCompanyId = ReportCatalogConstants.SCOPE_GROUP.equals(scopeType) ? null
                : ValueFormats.requireId(request.getCompanyId(), "公司ID");
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码",
                ReportCatalogSupport.CODE_MAX_LEN);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称",
                ReportCatalogSupport.NAME_MAX_LEN);
        int sortOrder = ReportCatalogSupport.nonNegativeInt(request.getSortOrder(), 0, "排序");
        String remark = ValueFormats.trimToNull(request.getRemark(), ReportCatalogSupport.REMARK_MAX_LEN,
                "备注");
        Long parentId = normalizeParentId(request.getParentId());
        String reason = ReportCatalogSupport.trimToNull(request.getReason());
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_UPDATE, ReportCatalogSupport.str(categoryId),
                scopeType, ReportCatalogSupport.str(requestedCompanyId),
                ReportCatalogSupport.str(parentId), code, name, ReportCatalogSupport.str(sortOrder),
                ReportCatalogSupport.str(remark), ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportCategory current = categoryMapper.selectById(categoryId);
        if (current == null) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
        if (current.getCompanyId() == null) {
            if (!ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
                throw new ServiceException("分类归属范围不允许修改");
            }
        } else {
            if (!current.getCompanyId().equals(requestedCompanyId)) {
                throw new ServiceException("报表分类不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), current.getCompanyId());
        }
        if (!code.equals(current.getCategoryCode())) {
            throw new ServiceException("分类编码不允许修改");
        }
        Long companyId = current.getCompanyId();
        requireCodeUnique(code, companyId, categoryId);
        ParentInfo parentInfo = resolveParent(parentId, categoryId, companyId, code);
        boolean parentChanged = !Objects.equals(current.getParentId(), parentId);
        if (parentChanged && hasChildren(categoryId)) {
            throw new ServiceException("存在子分类不允许调整上级分类");
        }
        ReportCategory patch = new ReportCategory();
        patch.setParentId(parentId);
        patch.setCategoryCode(code);
        patch.setCategoryName(name);
        patch.setCategoryLevel(parentInfo.level);
        patch.setCategoryPath(parentInfo.path);
        patch.setSortOrder(sortOrder);
        patch.setRemark(remark);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportCategoryStatusRequest request,
                             String rawKey) {
        ReportCategoryStatusRequest req = request == null ? new ReportCategoryStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long categoryId = ValueFormats.requireId(id, "分类ID");
        Long resolvedCompanyId = ReportCatalogSupport.resolveCompany(companyId, req.getCompanyId());
        String target = ReportCatalogSupport.normalizeRequired(
                ReportCatalogSupport.firstNonBlank(req.getTargetStatus(), req.getStatus()),
                ReportCatalogConstants.BINARY_STATUSES, "目标状态");
        String reason = ReportCatalogSupport.trimToNull(
                ReportCatalogSupport.firstNonBlank(req.getChangeReason(), req.getReason()));
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ,
                ReportCatalogConstants.ACTION_STATUS, ReportCatalogSupport.str(resolvedCompanyId),
                ReportCatalogSupport.str(categoryId), target, ReportCatalogSupport.str(reason)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportCategory current = categoryMapper.selectById(categoryId);
        if (current == null) {
            throw new ServiceException("报表分类不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            Long scopeCompanyId = ReportCatalogSupport.requireCompany(resolvedCompanyId);
            if (!current.getCompanyId().equals(scopeCompanyId)) {
                throw new ServiceException("报表分类不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(), scopeCompanyId);
        }
        if (!ReportCatalogConstants.BINARY_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("报表分类当前状态异常");
        }
        if (target.equals(current.getStatus())) {
            throw new ServiceException("报表分类当前已处于 " + target + " 状态，无需重复操作");
        }
        txService.transition(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWriteCompany(String scopeType, Long requestCompanyId,
                                     OperatorContext operator) {
        if (ReportCatalogConstants.SCOPE_GROUP.equals(scopeType)) {
            return null;
        }
        Long companyId = ValueFormats.requireId(requestCompanyId, "公司ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        return companyId;
    }

    private void requireCodeUnique(String code, Long companyId, Long excludeId) {
        var wrapper = Wrappers.<ReportCategory>lambdaQuery()
                .eq(ReportCategory::getCategoryCode, code);
        if (companyId == null) {
            wrapper.isNull(ReportCategory::getCompanyId);
        } else {
            wrapper.eq(ReportCategory::getCompanyId, companyId);
        }
        if (excludeId != null) {
            wrapper.ne(ReportCategory::getId, excludeId);
        }
        Long count = categoryMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private ParentInfo resolveParent(Long parentId, Long excludeId, Long companyId, String code) {
        if (parentId == null) {
            return new ParentInfo(1, "/" + code);
        }
        if (parentId.equals(excludeId)) {
            throw new ServiceException("父分类不能是当前分类自身");
        }
        ReportCategory parent = categoryMapper.selectById(parentId);
        if (parent == null) {
            throw new ServiceException("父分类不存在");
        }
        if (!Objects.equals(parent.getCompanyId(), companyId)) {
            throw new ServiceException("父分类必须与当前分类属于同一公司范围（同公司或均为集团公共分类）");
        }
        int parentLevel = parent.getCategoryLevel() == null ? 1 : parent.getCategoryLevel();
        int level = parentLevel + 1;
        if (level > ReportCatalogConstants.MAX_CATEGORY_DEPTH) {
            throw new ServiceException("分类层级不能超过 " + ReportCatalogConstants.MAX_CATEGORY_DEPTH
                    + " 级");
        }
        if (excludeId != null) {
            checkCycle(parent, excludeId);
        }
        String parentPath = ReportCatalogSupport.trimToNull(parent.getCategoryPath());
        if (parentPath == null) {
            parentPath = "/" + parent.getCategoryCode();
        }
        String path = parentPath + "/" + code;
        if (path.length() > ReportCatalogConstants.CATEGORY_PATH_MAX_LEN) {
            throw new ServiceException("分类路径超长，最多 "
                    + ReportCatalogConstants.CATEGORY_PATH_MAX_LEN + " 字符");
        }
        return new ParentInfo(level, path);
    }

    private void checkCycle(ReportCategory parent, Long selfId) {
        Long cursor = parent.getParentId();
        int guard = 0;
        while (cursor != null && guard++ <= ReportCatalogConstants.MAX_CATEGORY_DEPTH + 1) {
            if (selfId.equals(cursor)) {
                throw new ServiceException("父分类不能选择当前分类的下级分类");
            }
            ReportCategory ancestor = categoryMapper.selectById(cursor);
            if (ancestor == null) {
                break;
            }
            cursor = ancestor.getParentId();
        }
    }

    private boolean hasChildren(Long categoryId) {
        Long count = categoryMapper.selectCount(Wrappers.<ReportCategory>lambdaQuery()
                .eq(ReportCategory::getParentId, categoryId));
        return count != null && count > 0L;
    }

    private static Long normalizeParentId(Long parentId) {
        return parentId == null || parentId <= 0L ? null : parentId;
    }

    private ReportCategoryVO toVO(ReportCategory category) {
        ReportCategoryVO vo = new ReportCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setScopeType(category.getCompanyId() == null
                ? ReportCatalogConstants.SCOPE_GROUP : ReportCatalogConstants.SCOPE_COMPANY);
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryPath(category.getCategoryPath());
        vo.setCategoryLevel(category.getCategoryLevel());
        vo.setSortOrder(category.getSortOrder());
        vo.setStatus(category.getStatus());
        vo.setRemark(category.getRemark());
        vo.setCreatedBy(ValueFormats.id(category.getCreatedBy()));
        vo.setCreatedAt(ReportCatalogSupport.dateTime(category.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(category.getUpdatedBy()));
        vo.setUpdatedAt(ReportCatalogSupport.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private static final class ParentInfo {
        private final int level;
        private final String path;

        private ParentInfo(int level, String path) {
            this.level = level;
            this.path = path;
        }
    }
}
