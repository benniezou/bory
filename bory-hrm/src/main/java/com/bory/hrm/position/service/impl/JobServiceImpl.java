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
import com.bory.hrm.position.domain.Job;
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.mapper.JobMapper;
import com.bory.hrm.position.service.IJobService;
import com.bory.hrm.support.CompanyContext;

@Service("hrmPositionJobServiceImpl")
public class JobServiceImpl implements IJobService
{
    private static final String STATUS_ACTIVE = "ACTIVE";
    private final JobMapper jobMapper;
    private final JobCategoryMapper jobCategoryMapper;
    private final CompanyContext companyContext;

    public JobServiceImpl(JobMapper jobMapper, JobCategoryMapper jobCategoryMapper, CompanyContext companyContext)
    {
        this.jobMapper = jobMapper;
        this.jobCategoryMapper = jobCategoryMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<Job> selectPage(Page<Job> page, Job query)
    {
        Long companyId = companyContext.getCompanyId();
        Job q = query == null ? new Job() : query;
        LambdaQueryWrapper<Job> wrapper = Wrappers.<Job>lambdaQuery()
                .eq(Job::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getJobName()), Job::getJobName, q.getJobName())
                .like(StringUtils.hasText(q.getJobCode()), Job::getJobCode, q.getJobCode())
                .eq(q.getJobCategoryId() != null, Job::getJobCategoryId, q.getJobCategoryId())
                .eq(StringUtils.hasText(q.getStatus()), Job::getStatus, q.getStatus())
                .orderByAsc(Job::getSortOrder)
                .orderByAsc(Job::getId);
        return jobMapper.selectPage(page, wrapper);
    }

    @Override
    public Job getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        Job job = requireExisting(companyId, id);
        validateCategory(companyId, job.getJobCategoryId());
        return job;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Job create(Job job, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        validateCategory(companyId, job.getJobCategoryId());
        job.setId(null);
        job.setCompanyId(companyId);
        if (job.getSortOrder() == null) job.setSortOrder(0);
        if (job.getStatus() == null) job.setStatus(STATUS_ACTIVE);
        job.setCreateBy(operator);
        job.setUpdateBy(operator);
        try
        {
            jobMapper.insert(job);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("职务编码已存在，禁止重复创建");
        }
        return job;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Job update(Job job, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (job.getId() == null) throw new ServiceException("职务ID不能为空");
        Long companyId = companyContext.getCompanyId();
        Job existing = requireExisting(companyId, job.getId());
        validateCategory(companyId, job.getJobCategoryId());
        String code = existing.getJobCode();
        existing.setJobName(job.getJobName());
        existing.setJobCategoryId(job.getJobCategoryId());
        if (job.getSortOrder() != null) existing.setSortOrder(job.getSortOrder());
        if (StringUtils.hasText(job.getStatus())) existing.setStatus(job.getStatus());
        existing.setRemark(job.getRemark());
        existing.setJobCode(code);
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        jobMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        requireExisting(companyId, id);
        if (jobMapper.countPositionReferences(id) > 0)
        {
            throw new ServiceException("职务已被岗位引用，不能删除");
        }
        Job del = new Job();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        jobMapper.deleteById(del);
    }

    private Job requireExisting(Long companyId, Long id)
    {
        Job job = id == null ? null : jobMapper.selectById(id);
        if (job == null || (job.getCompanyId() != null && !companyId.equals(job.getCompanyId())))
        {
            throw new ServiceException("职务不存在");
        }
        return job;
    }

    private void validateCategory(Long companyId, Long categoryId)
    {
        if (categoryId == null) throw new ServiceException("职务类别不能为空");
        JobCategory category = jobCategoryMapper.selectById(categoryId);
        if (category == null || !STATUS_ACTIVE.equals(category.getStatus())
                || (category.getCompanyId() != null && !companyId.equals(category.getCompanyId())))
        {
            throw new ServiceException("职务类别不存在或已停用");
        }
    }

    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null) throw new ServiceException("操作人不能为空");
        return String.valueOf(operatorId);
    }
}
