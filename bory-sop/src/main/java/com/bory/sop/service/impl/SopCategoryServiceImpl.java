package com.bory.sop.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopCategory;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.mapper.SopCategoryMapper;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.service.ISopCategoryService;
import com.bory.sop.support.SopConstants;

/**
 * SOP 分类服务实现：同父同名防护、物化路径维护、循环父级防护、占用防护。
 */
@Service
public class SopCategoryServiceImpl implements ISopCategoryService
{
    @Autowired
    private SopCategoryMapper categoryMapper;

    @Autowired
    private SopMasterMapper masterMapper;

    @Override
    public List<SopCategory> list(SopCategory query)
    {
        LambdaQueryWrapper<SopCategory> w = Wrappers.lambdaQuery();
        if (query != null)
        {
            w.eq(query.getParentId() != null, SopCategory::getParentId, query.getParentId());
            w.eq(query.getStatus() != null && !query.getStatus().isBlank(), SopCategory::getStatus, query.getStatus());
            w.like(query.getCategoryName() != null && !query.getCategoryName().isBlank(),
                    SopCategory::getCategoryName, query.getCategoryName());
        }
        w.orderByAsc(SopCategory::getParentId).orderByAsc(SopCategory::getSortNo).orderByAsc(SopCategory::getId);
        return categoryMapper.selectList(w);
    }

    @Override
    public SopCategory getInfo(Long id)
    {
        SopCategory category = categoryMapper.selectById(id);
        if (category == null)
        {
            throw new ServiceException("分类不存在: " + id);
        }
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(SopCategory category, Long operatorId)
    {
        requireText(category.getCategoryCode(), "分类编码不能为空");
        requireText(category.getCategoryName(), "分类名称不能为空");
        if (existsCode(category.getCategoryCode(), null))
        {
            throw new ServiceException("分类编码已存在: " + category.getCategoryCode());
        }
        guardSameNameUnderParent(category.getParentId(), category.getCategoryName(), null);
        category.setId(null);
        category.setTreePath(buildTreePath(category.getParentId()));
        if (category.getStatus() == null || category.getStatus().isBlank())
        {
            category.setStatus(SopConstants.ENABLED);
        }
        if (category.getSortNo() == null)
        {
            category.setSortNo(0);
        }
        categoryMapper.insert(category);
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SopCategory category, Long operatorId)
    {
        SopCategory current = getInfo(category.getId());
        if (category.getParentId() != null && category.getParentId().equals(category.getId()))
        {
            throw new ServiceException("父分类不能是自身");
        }
        if (category.getParentId() != null && !category.getParentId().equals(current.getParentId()))
        {
            SopCategory parent = getInfo(category.getParentId());
            // 循环防护：新父级的物化路径若落在本节点子树前缀内则拒绝
            if (parent.getTreePath() != null && parent.getTreePath().startsWith(current.getTreePath()))
            {
                throw new ServiceException("不能把分类挂到自身子树下");
            }
            category.setTreePath(buildTreePath(category.getParentId()));
        }
        guardSameNameUnderParent(category.getParentId() == null ? current.getParentId() : category.getParentId(),
                category.getCategoryName() == null ? current.getCategoryName() : category.getCategoryName(),
                category.getId());
        if (category.getCategoryCode() != null && !category.getCategoryCode().equals(current.getCategoryCode())
                && existsCode(category.getCategoryCode(), category.getId()))
        {
            throw new ServiceException("分类编码已存在: " + category.getCategoryCode());
        }
        OptimisticLockUtils.checkUpdated(categoryMapper.updateById(category),
                "分类已被他人修改，请刷新后重试");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        getInfo(id);
        Long children = categoryMapper.selectCount(Wrappers.<SopCategory>lambdaQuery()
                .eq(SopCategory::getParentId, id));
        if (children != null && children > 0)
        {
            throw new ServiceException("存在子分类，不能删除");
        }
        Long referenced = masterMapper.selectCount(Wrappers.<SopMaster>lambdaQuery()
                .eq(SopMaster::getCategoryId, id));
        if (referenced != null && referenced > 0)
        {
            throw new ServiceException("分类下存在 SOP 主档，不能删除（请改用停用）");
        }
        categoryMapper.deleteById(id);
    }

    private String buildTreePath(Long parentId)
    {
        if (parentId == null)
        {
            return "/";
        }
        SopCategory parent = getInfo(parentId);
        return parent.getTreePath() + parentId + "/";
    }

    private void guardSameNameUnderParent(Long parentId, String name, Long excludeId)
    {
        if (name == null || name.isBlank())
        {
            return;
        }
        LambdaQueryWrapper<SopCategory> w = Wrappers.lambdaQuery();
        w.eq(SopCategory::getCategoryName, name);
        if (parentId == null)
        {
            w.isNull(SopCategory::getParentId);
        }
        else
        {
            w.eq(SopCategory::getParentId, parentId);
        }
        w.ne(excludeId != null, SopCategory::getId, excludeId);
        Long sameName = categoryMapper.selectCount(w);
        if (sameName != null && sameName > 0)
        {
            throw new ServiceException("同父级下已存在同名分类: " + name);
        }
    }

    private boolean existsCode(String code, Long excludeId)
    {
        LambdaQueryWrapper<SopCategory> w = Wrappers.lambdaQuery();
        w.eq(SopCategory::getCategoryCode, code);
        w.ne(excludeId != null, SopCategory::getId, excludeId);
        Long n = categoryMapper.selectCount(w);
        return n != null && n > 0;
    }

    private static void requireText(String v, String message)
    {
        if (v == null || v.isBlank())
        {
            throw new ServiceException(message);
        }
    }
}
