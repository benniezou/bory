package com.bory.gad.visitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.domain.VisitorCategory;
import com.bory.gad.visitor.dto.VisitorCategoryRequest;
import com.bory.gad.visitor.mapper.VisitorCategoryMapper;
import com.bory.gad.visitor.service.VisitorCategoryService;
import com.bory.gad.visitor.support.VisitorAuditSupport;
import com.bory.gad.visitor.vo.VisitorCategoryVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 访客分类字典维护（GAD-05.1）。
 *
 * <p>唯一键 uk_gad_visitor_category(company_id, category_code) 会拦截已逻辑删除的同码行，
 * 因此除未删除行查重外，还需捕获 DuplicateKeyException 统一转成「分类编码已存在」。
 */
@Service
public class VisitorCategoryServiceImpl implements VisitorCategoryService {

    private static final String BIZ = "VISITOR_CATEGORY";

    private final VisitorCategoryMapper visitorCategoryMapper;

    private final VisitorAuditSupport visitorAuditSupport;

    private final CompanyScopeResolver companyScopeResolver;

    public VisitorCategoryServiceImpl(VisitorCategoryMapper visitorCategoryMapper,
                                      VisitorAuditSupport visitorAuditSupport,
                                      CompanyScopeResolver companyScopeResolver) {
        this.visitorCategoryMapper = visitorCategoryMapper;
        this.visitorAuditSupport = visitorAuditSupport;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public List<VisitorCategoryVO> list(Long companyId, String status, String keyword) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        LambdaQueryWrapper<VisitorCategory> wrapper = Wrappers.<VisitorCategory>lambdaQuery()
                .eq(VisitorCategory::getCompanyId, companyId)
                .eq(StringUtils.hasText(status), VisitorCategory::getStatus, trim(status));
        String kw = trim(keyword);
        if (StringUtils.hasText(kw)) {
            wrapper.and(w -> w.like(VisitorCategory::getCategoryCode, kw)
                    .or().like(VisitorCategory::getCategoryName, kw));
        }
        wrapper.orderByAsc(VisitorCategory::getSortOrder).orderByAsc(VisitorCategory::getId);
        List<VisitorCategoryVO> result = new ArrayList<>();
        for (VisitorCategory row : visitorCategoryMapper.selectList(wrapper)) {
            result.add(toVO(row));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(VisitorCategoryRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码", 64);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称", 128);
        if (request.getParentId() != null) {
            requireParent(companyId, request.getParentId(), null);
        }
        String description = ValueFormats.trimToNull(request.getDescription(), 500, "分类说明");
        Integer sortOrder = request.getSortOrder() == null ? 0 : request.getSortOrder();
        String status = resolveStatus(request.getStatus(), VisitorCategory.STATUS_ACTIVE);
        requireCodeUnique(companyId, code, null);

        LocalDateTime now = LocalDateTime.now();
        VisitorCategory entity = new VisitorCategory();
        entity.setCompanyId(companyId);
        entity.setCategoryCode(code);
        entity.setCategoryName(name);
        entity.setParentId(request.getParentId());
        entity.setDescription(description);
        entity.setSortOrder(sortOrder);
        entity.setStatus(status);
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        entity.setVersionNo(1);
        entity.setDelFlag("0");
        try {
            visitorCategoryMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("categoryCode", code);
        after.put("categoryName", name);
        after.put("parentId", entity.getParentId());
        after.put("description", description);
        after.put("sortOrder", sortOrder);
        after.put("status", status);
        visitorAuditSupport.logBusiness(companyId, BIZ, entity.getId(), "CREATE", null, after, null, operator);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, VisitorCategoryRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        VisitorCategory current = visitorCategoryMapper.selectOne(Wrappers.<VisitorCategory>lambdaQuery()
                .eq(VisitorCategory::getCompanyId, companyId)
                .eq(VisitorCategory::getId, id));
        if (current == null) {
            throw new ServiceException("访客分类不存在或已删除");
        }
        if (request.getVersion() == null || !request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }
        String code = ValueFormats.requireText(request.getCategoryCode(), "分类编码", 64);
        String name = ValueFormats.requireText(request.getCategoryName(), "分类名称", 128);
        Long parentId = current.getParentId();
        if (request.getParentId() != null) {
            requireParent(companyId, request.getParentId(), id);
            parentId = request.getParentId();
        }
        String description = request.getDescription() == null ? current.getDescription()
                : ValueFormats.trimToNull(request.getDescription(), 500, "分类说明");
        Integer sortOrder = request.getSortOrder() == null ? current.getSortOrder() : request.getSortOrder();
        String status = StringUtils.hasText(request.getStatus())
                ? resolveStatus(request.getStatus(), current.getStatus()) : current.getStatus();
        requireCodeUnique(companyId, code, id);

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("categoryCode", current.getCategoryCode());
        before.put("categoryName", current.getCategoryName());
        before.put("parentId", current.getParentId());
        before.put("description", current.getDescription());
        before.put("sortOrder", current.getSortOrder());
        before.put("status", current.getStatus());

        LocalDateTime now = LocalDateTime.now();
        int rows;
        try {
            rows = visitorCategoryMapper.update(null, Wrappers.<VisitorCategory>lambdaUpdate()
                    .eq(VisitorCategory::getCompanyId, companyId)
                    .eq(VisitorCategory::getId, id)
                    .eq(VisitorCategory::getVersionNo, request.getVersion())
                    .set(VisitorCategory::getCategoryCode, code)
                    .set(VisitorCategory::getCategoryName, name)
                    .set(VisitorCategory::getParentId, parentId)
                    .set(VisitorCategory::getDescription, description)
                    .set(VisitorCategory::getSortOrder, sortOrder)
                    .set(VisitorCategory::getStatus, status)
                    .set(VisitorCategory::getUpdatedBy, operator.getOperatorId())
                    .set(VisitorCategory::getUpdatedAt, now)
                    .set(VisitorCategory::getVersionNo, request.getVersion() + 1));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分类编码已存在");
        }
        if (rows == 0) {
            throw new ServiceException("数据已被他人修改，请刷新后重试");
        }

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("categoryCode", code);
        after.put("categoryName", name);
        after.put("parentId", parentId);
        after.put("description", description);
        after.put("sortOrder", sortOrder);
        after.put("status", status);
        visitorAuditSupport.logBusiness(companyId, BIZ, id, "UPDATE", before, after, null, operator);
    }

    // ------------------------------------------------------------ 内部

    private void requireParent(Long companyId, Long parentId, Long selfId) {
        if (selfId != null && parentId.equals(selfId)) {
            throw new ServiceException("父分类不能为自身");
        }
        VisitorCategory parent = visitorCategoryMapper.selectOne(Wrappers.<VisitorCategory>lambdaQuery()
                .eq(VisitorCategory::getCompanyId, companyId)
                .eq(VisitorCategory::getId, parentId));
        if (parent == null) {
            throw new ServiceException("父分类不存在或已删除");
        }
    }

    private void requireCodeUnique(Long companyId, String code, Long excludeId) {
        long count = visitorCategoryMapper.selectCount(Wrappers.<VisitorCategory>lambdaQuery()
                .eq(VisitorCategory::getCompanyId, companyId)
                .eq(VisitorCategory::getCategoryCode, code)
                .ne(excludeId != null, VisitorCategory::getId, excludeId));
        if (count > 0) {
            throw new ServiceException("分类编码已存在");
        }
    }

    private static String resolveStatus(String raw, String defaultStatus) {
        if (!StringUtils.hasText(raw)) {
            return defaultStatus;
        }
        String status = raw.trim();
        if (!VisitorCategory.STATUS_ACTIVE.equals(status) && !VisitorCategory.STATUS_DISABLED.equals(status)) {
            throw new ServiceException("分类状态仅支持 ACTIVE/DISABLED");
        }
        return status;
    }

    private static VisitorCategoryVO toVO(VisitorCategory row) {
        VisitorCategoryVO vo = new VisitorCategoryVO();
        vo.setId(ValueFormats.id(row.getId()));
        vo.setCompanyId(ValueFormats.id(row.getCompanyId()));
        vo.setCategoryCode(row.getCategoryCode());
        vo.setCategoryName(row.getCategoryName());
        vo.setParentId(ValueFormats.id(row.getParentId()));
        vo.setDescription(row.getDescription());
        vo.setSortOrder(row.getSortOrder());
        vo.setStatus(row.getStatus());
        vo.setCreatedBy(ValueFormats.id(row.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(row.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(row.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(row.getUpdatedAt()));
        vo.setVersion(row.getVersionNo());
        return vo;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
