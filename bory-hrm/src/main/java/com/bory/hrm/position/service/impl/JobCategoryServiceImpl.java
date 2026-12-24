package com.bory.hrm.position.service.impl;

import java.util.Date;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.service.IJobCategoryService;
import com.bory.hrm.support.CompanyContext;

@Service
public class JobCategoryServiceImpl implements IJobCategoryService
{
    private static final String STATUS_ACTIVE = "ACTIVE";
    private final JobCategoryMapper jobCategoryMapper;
    private final CompanyContext companyContext;

    public JobCategoryServiceImpl(JobCategoryMapper jobCategoryMapper, CompanyContext companyContext)
    {
        this.jobCategoryMapper = jobCategoryMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<JobCategory> selectPage(Page<JobCategory> page, JobCategory query)
    {
        Long companyId = companyContext.getCompanyId();
        JobCategory q = query == null ? new JobCategory() : query;
        LambdaQueryWrapper<JobCategory> wrapper = Wrappers.<JobCategory>lambdaQuery()
                .eq(JobCategory::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getCategoryName()), JobCategory::getCategoryName, q.getCategoryName())
                .like(StringUtils.hasText(q.getCategoryCode()), JobCategory::getCategoryCode, q.getCategoryCode())
                .eq(StringUtils.hasText(q.getStatus()), JobCategory::getStatus, q.getStatus())
                .orderByAsc(JobCategory::getSortOrder)
                .orderByAsc(JobCategory::getId);
        return jobCategoryMapper.selectPage(page, wrapper);
    }

    @Override
    public JobCategory getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        JobCategory category = id == null ? null : jobCategoryMapper.selectById(id);
        if (category == null || (category.getCompanyId() != null && !companyId.equals(category.getCompanyId())))
        {
            throw new ServiceException("职务类别不存在");
        }
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JobCategory create(JobCategory category, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        category.setId(null);
        category.setCompanyId(companyId);
        if (category.getSortOrder() == null) category.setSortOrder(0);
        if (category.getStatus() == null) category.setStatus(STATUS_ACTIVE);
        category.setCreateBy(operator);
        category.setUpdateBy(operator);
        try
        {
            jobCategoryMapper.insert(category);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("职务类别编码已存在，禁止重复创建");
        }
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JobCategory update(JobCategory category, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (category.getId() == null) throw new ServiceException("职务类别ID不能为空");
        Long companyId = companyContext.getCompanyId();
        JobCategory existing = jobCategoryMapper.selectById(category.getId());
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职务类别不存在");
        }
        String code = existing.getCategoryCode();
        existing.setCategoryName(category.getCategoryName());
        if (category.getSortOrder() != null) existing.setSortOrder(category.getSortOrder());
        if (StringUtils.hasText(category.getStatus())) existing.setStatus(category.getStatus());
        existing.setRemark(category.getRemark());
        existing.setCategoryCode(code);
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        jobCategoryMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        JobCategory existing = id == null ? null : jobCategoryMapper.selectById(id);
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职务类别不存在");
        }
        if (jobCategoryMapper.countJobReferences(id) > 0)
        {
            throw new ServiceException("职务类别已被职务引用，不能删除");
        }
        if (jobCategoryMapper.countPositionReferences(id) > 0)
        {
            throw new ServiceException("职务类别已被岗位引用，不能删除");
        }
        JobCategory del = new JobCategory();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        jobCategoryMapper.deleteById(del);
    }

    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null) throw new ServiceException("操作人不能为空");
        return String.valueOf(operatorId);
    }
}
