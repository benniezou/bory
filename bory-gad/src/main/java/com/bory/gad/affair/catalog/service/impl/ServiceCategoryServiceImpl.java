package com.bory.gad.affair.catalog.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.dto.ServiceCategoryQuery;
import com.bory.gad.affair.catalog.dto.ServiceCategoryUpsertRequest;
import com.bory.gad.affair.catalog.mapper.ServiceCategoryMapper;
import com.bory.gad.affair.catalog.service.IServiceCategoryService;
import com.bory.gad.affair.catalog.vo.ServiceCategoryVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 行政服务分类编排（GAD-09.1）。
 *
 * <p>category_path 由服务端按 /parentPath/自身ID 生成（根节点 /ID）；
 * 父级调整时校验同公司、不能选择自己、不能形成循环；分类编码同公司唯一；启停通过独立动作并 CAS 校验。
 */
@Service
public class ServiceCategoryServiceImpl implements IServiceCategoryService {

    private static final String BIZ = ServiceCategoryTxService.BIZ;

    private static final int MAX_TREE_DEPTH = 50;

    private final ServiceCategoryTxService txService;

    private final ServiceCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ServiceCategoryServiceImpl(ServiceCategoryTxService txService, ServiceCategoryMapper categoryMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ServiceCategoryVO> page(ServiceCategoryQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ServiceCategory> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ServiceCategory>lambdaQuery()
                .eq(ServiceCategory::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), ServiceCategory::getStatus, trim(query.getStatus()))
                .eq(query.getParentId() != null, ServiceCategory::getParentId, query.getParentId())
                .orderByAsc(ServiceCategory::getSortOrder)
                .orderByAsc(ServiceCategory::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(ServiceCategory::getCategoryCode, kw).or()
                    .like(ServiceCategory::getCategoryName, kw));
        }
        IPage<ServiceCategory> source = categoryMapper.selectPage(page, wrapper);
        Page<ServiceCategoryVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ServiceCategoryVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(require(company, id));
    }

    @Override
    public String create(ServiceCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ServiceCatalogConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码", 64);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称", 128);
        String description = ValueFormats.trimToNull(request.getDescription(), 1000, "分类说明");
        Integer sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        String status = normalizeStatus(request.getStatus(), ServiceCatalogConstants.STATUS_ACTIVE);
        ServiceCategory parent = resolveParent(companyId, request.getParentId(), null);
        requireCodeUnique(companyId, code, null);
        long id = IdWorker.getId();
        ServiceCategory category = new ServiceCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setParentId(request.getParentId());
        category.setCategoryPath(pathOf(parent) + "/" + id);
        category.setDescription(description);
        category.setSortOrder(sortOrder);
        category.setStatus(status);
        return String.valueOf(txService.create(category, operator, key, fingerprint));
    }

    @Override
    public void update(ServiceCategoryUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少分类ID");
        }
        String fingerprint = fingerprint(ServiceCatalogConstants.ACTION_UPDATE, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceCategory current = require(companyId, request.getId());
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码", 64);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称", 128);
        String description = ValueFormats.trimToNull(request.getDescription(), 1000, "分类说明");
        Integer sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        ServiceCategory parent = resolveParent(companyId, request.getParentId(), current.getId());
        requireCodeUnique(companyId, code, current.getId());
        ServiceCategory patch = new ServiceCategory();
        patch.setId(current.getId());
        patch.setCategoryCode(code);
        patch.setCategoryName(name);
        patch.setParentId(request.getParentId());
        patch.setCategoryPath(pathOf(parent) + "/" + current.getId());
        patch.setDescription(description);
        patch.setSortOrder(sortOrder);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void enable(Long companyId, Long id, String reason, String rawKey) {
        setStatus(companyId, id, ServiceCatalogConstants.STATUS_ACTIVE, ServiceCatalogConstants.ACTION_ENABLE,
                reason, rawKey);
    }

    @Override
    public void disable(Long companyId, Long id, String reason, String rawKey) {
        setStatus(companyId, id, ServiceCatalogConstants.STATUS_INACTIVE, ServiceCatalogConstants.ACTION_DISABLE,
                reason, rawKey);
    }

    private void setStatus(Long companyIdRaw, Long id, String targetStatus, String actionCode, String reason,
                           String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (id == null) {
            throw new ServiceException("缺少分类ID");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, actionCode, str(companyId), str(id)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        ServiceCategory current = require(companyId, id);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException(ServiceCatalogConstants.STATUS_ACTIVE.equals(targetStatus)
                    ? "分类已处于启用状态" : "分类已处于停用状态");
        }
        String reasonText = ValueFormats.trimToNull(reason, 1000, "操作原因");
        ServiceCategory patch = new ServiceCategory();
        patch.setStatus(targetStatus);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.toggle(companyId, current, patch, actionCode, reasonText, operator, key, fingerprint);
    }

    private ServiceCategory resolveParent(Long companyId, Long parentId, Long selfId) {
        if (parentId == null) {
            return null;
        }
        if (selfId != null && Objects.equals(parentId, selfId)) {
            throw new ServiceException("上级分类不能选择自己");
        }
        if (parentId <= 0L) {
            throw new ServiceException("上级分类不存在或不属于当前公司");
        }
        ServiceCategory parent = txService.selectInCompany(companyId, parentId);
        if (parent == null) {
            throw new ServiceException("上级分类不存在或不属于当前公司");
        }
        if (selfId != null) {
            assertNoCycle(companyId, selfId, parent);
        }
        return parent;
    }

    private void assertNoCycle(Long companyId, Long selfId, ServiceCategory parent) {
        Set<Long> visited = new HashSet<>();
        ServiceCategory cursor = parent;
        int depth = 0;
        while (cursor != null) {
            if (Objects.equals(cursor.getId(), selfId)) {
                throw new ServiceException("上级分类不能形成循环");
            }
            if (!visited.add(cursor.getId())) {
                throw new ServiceException("上级分类不能形成循环");
            }
            if (++depth > MAX_TREE_DEPTH) {
                throw new ServiceException("上级分类层级过深，无法形成有效分类树");
            }
            if (cursor.getParentId() == null) {
                return;
            }
            cursor = txService.selectInCompany(companyId, cursor.getParentId());
        }
    }

    private void requireCodeUnique(Long companyId, String code, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<ServiceCategory>lambdaQuery()
                .eq(ServiceCategory::getCompanyId, companyId)
                .eq(ServiceCategory::getCategoryCode, code)
                .ne(excludeId != null, ServiceCategory::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private ServiceCategory require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少分类ID");
        }
        ServiceCategory current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("服务分类不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, ServiceCategoryUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getCategoryCode()), trim(request.getCategoryName()),
                    str(request.getParentId()), trim(request.getDescription()), str(request.getSortOrder()),
                    trim(request.getStatus())));
        }
        return RequestFingerprint.of(parts);
    }

    private ServiceCategoryVO toVO(ServiceCategory category) {
        ServiceCategoryVO vo = new ServiceCategoryVO();
        vo.setId(ValueFormats.id(category.getId()));
        vo.setCompanyId(ValueFormats.id(category.getCompanyId()));
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(ValueFormats.id(category.getParentId()));
        vo.setCategoryPath(category.getCategoryPath());
        vo.setDescription(category.getDescription());
        vo.setSortOrder(category.getSortOrder());
        vo.setStatus(category.getStatus());
        vo.setCreatedAt(ValueFormats.dateTime(category.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(category.getUpdatedAt()));
        return vo;
    }

    private static String normalizeStatus(String raw, String fallback) {
        if (!StringUtils.hasText(raw)) {
            return fallback;
        }
        String status = raw.trim().toUpperCase();
        if (!ServiceCatalogConstants.ALL_STATUSES.contains(status)) {
            throw new ServiceException("分类状态不正确，仅支持 ACTIVE/INACTIVE");
        }
        return status;
    }

    private static String pathOf(ServiceCategory parent) {
        if (parent == null) {
            return "";
        }
        return parent.getCategoryPath() == null ? "/" + parent.getId() : parent.getCategoryPath();
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
