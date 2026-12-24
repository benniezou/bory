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
import com.bory.hrm.position.domain.JobGrade;
import com.bory.hrm.position.mapper.JobGradeMapper;
import com.bory.hrm.position.service.IJobGradeService;
import com.bory.hrm.support.CompanyContext;

@Service
public class JobGradeServiceImpl implements IJobGradeService
{
    private static final String STATUS_ACTIVE = "ACTIVE";
    private final JobGradeMapper jobGradeMapper;
    private final CompanyContext companyContext;

    public JobGradeServiceImpl(JobGradeMapper jobGradeMapper, CompanyContext companyContext)
    {
        this.jobGradeMapper = jobGradeMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<JobGrade> selectPage(Page<JobGrade> page, JobGrade query)
    {
        Long companyId = companyContext.getCompanyId();
        JobGrade q = query == null ? new JobGrade() : query;
        LambdaQueryWrapper<JobGrade> wrapper = Wrappers.<JobGrade>lambdaQuery()
                .eq(JobGrade::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getGradeName()), JobGrade::getGradeName, q.getGradeName())
                .like(StringUtils.hasText(q.getGradeCode()), JobGrade::getGradeCode, q.getGradeCode())
                .eq(StringUtils.hasText(q.getStatus()), JobGrade::getStatus, q.getStatus())
                .orderByAsc(JobGrade::getGradeRank)
                .orderByAsc(JobGrade::getId);
        return jobGradeMapper.selectPage(page, wrapper);
    }

    @Override
    public JobGrade getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        JobGrade grade = id == null ? null : jobGradeMapper.selectById(id);
        if (grade == null || (grade.getCompanyId() != null && !companyId.equals(grade.getCompanyId())))
        {
            throw new ServiceException("职等不存在");
        }
        return grade;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JobGrade create(JobGrade grade, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        grade.setId(null);
        grade.setCompanyId(companyId);
        if (grade.getGradeRank() == null) grade.setGradeRank(0);
        if (grade.getStatus() == null) grade.setStatus(STATUS_ACTIVE);
        grade.setCreateBy(operator);
        grade.setUpdateBy(operator);
        try
        {
            jobGradeMapper.insert(grade);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("职等编码已存在，禁止重复创建");
        }
        return grade;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JobGrade update(JobGrade grade, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (grade.getId() == null) throw new ServiceException("职等ID不能为空");
        Long companyId = companyContext.getCompanyId();
        JobGrade existing = jobGradeMapper.selectById(grade.getId());
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职等不存在");
        }
        String code = existing.getGradeCode();
        existing.setGradeName(grade.getGradeName());
        if (grade.getGradeRank() != null) existing.setGradeRank(grade.getGradeRank());
        if (StringUtils.hasText(grade.getStatus())) existing.setStatus(grade.getStatus());
        existing.setRemark(grade.getRemark());
        existing.setGradeCode(code);
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        jobGradeMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        JobGrade existing = id == null ? null : jobGradeMapper.selectById(id);
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职等不存在");
        }
        if (jobGradeMapper.countPositionReferences(id) > 0)
        {
            throw new ServiceException("职等已被岗位引用，不能删除");
        }
        JobGrade del = new JobGrade();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        jobGradeMapper.deleteById(del);
    }

    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null) throw new ServiceException("操作人不能为空");
        return String.valueOf(operatorId);
    }
}
