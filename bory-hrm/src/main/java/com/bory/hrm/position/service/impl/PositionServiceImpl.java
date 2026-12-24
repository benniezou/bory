package com.bory.hrm.position.service.impl;

import java.util.Date;
import java.util.Objects;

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
import com.bory.hrm.position.domain.JobGrade;
import com.bory.hrm.position.domain.JobLevel;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.mapper.JobGradeMapper;
import com.bory.hrm.position.mapper.JobLevelMapper;
import com.bory.hrm.position.mapper.JobMapper;
import com.bory.hrm.position.mapper.PositionMapper;
import com.bory.hrm.position.service.IPositionService;
import com.bory.hrm.support.CompanyContext;

@Service
public class PositionServiceImpl implements IPositionService
{
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final PositionMapper positionMapper;
    private final JobCategoryMapper jobCategoryMapper;
    private final JobMapper jobMapper;
    private final JobLevelMapper jobLevelMapper;
    private final JobGradeMapper jobGradeMapper;
    private final CompanyContext companyContext;

    public PositionServiceImpl(PositionMapper positionMapper,
                               JobCategoryMapper jobCategoryMapper,
                               JobMapper jobMapper,
                               JobLevelMapper jobLevelMapper,
                               JobGradeMapper jobGradeMapper,
                               CompanyContext companyContext)
    {
        this.positionMapper = positionMapper;
        this.jobCategoryMapper = jobCategoryMapper;
        this.jobMapper = jobMapper;
        this.jobLevelMapper = jobLevelMapper;
        this.jobGradeMapper = jobGradeMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<Position> selectPage(Page<Position> page, Position query)
    {
        Long companyId = companyContext.getCompanyId();
        Position q = query == null ? new Position() : query;
        LambdaQueryWrapper<Position> wrapper = Wrappers.<Position>lambdaQuery()
                .eq(Position::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getPositionName()), Position::getPositionName, q.getPositionName())
                .like(StringUtils.hasText(q.getPositionCode()), Position::getPositionCode, q.getPositionCode())
                .eq(q.getJobCategoryId() != null, Position::getJobCategoryId, q.getJobCategoryId())
                .eq(q.getJobId() != null, Position::getJobId, q.getJobId())
                .eq(q.getJobGradeId() != null, Position::getJobGradeId, q.getJobGradeId())
                .eq(StringUtils.hasText(q.getStatus()), Position::getStatus, q.getStatus())
                .orderByAsc(Position::getSortOrder)
                .orderByAsc(Position::getPositionCode)
                .orderByAsc(Position::getId);
        return positionMapper.selectPage(page, wrapper);
    }

    @Override
    public Position getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        Position position = requireExisting(companyId, id);
        validateReferences(companyId, position);
        return position;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Position create(Position position, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        validateReferences(companyId, position);
        position.setId(null);
        position.setCompanyId(companyId);
        if (position.getSortOrder() == null) position.setSortOrder(0);
        if (position.getStatus() == null) position.setStatus(STATUS_ACTIVE);
        position.setCreateBy(operator);
        position.setUpdateBy(operator);
        try
        {
            positionMapper.insert(position);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("岗位编码已存在，禁止重复创建");
        }
        return position;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Position update(Position position, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (position.getId() == null) throw new ServiceException("岗位ID不能为空");
        Long companyId = companyContext.getCompanyId();
        Position existing = requireExisting(companyId, position.getId());
        validateReferences(companyId, position);
        String positionCode = existing.getPositionCode();
        existing.setPositionName(position.getPositionName());
        existing.setPositionFullName(position.getPositionFullName());
        existing.setSortOrder(position.getSortOrder() == null ? 0 : position.getSortOrder());
        existing.setJobCategoryId(position.getJobCategoryId());
        existing.setJobId(position.getJobId());
        existing.setJobLevelId(position.getJobLevelId());
        existing.setJobGradeId(position.getJobGradeId());
        existing.setDescription(position.getDescription());
        existing.setQualificationRequired(position.getQualificationRequired());
        if (StringUtils.hasText(position.getStatus())) existing.setStatus(position.getStatus());
        existing.setRemark(position.getRemark());
        existing.setPositionCode(positionCode);
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        positionMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        requireExisting(companyId, id);
        if (positionMapper.countUserPostByPositionId(id) > 0)
        {
            throw new ServiceException("岗位已分配用户，不能删除");
        }
        if (positionMapper.countEmployeeAssignmentByPositionId(id) > 0)
        {
            throw new ServiceException("岗位已被员工任职引用，不能删除");
        }
        if (positionMapper.countPositionRelationByPositionId(id) > 0)
        {
            throw new ServiceException("岗位存在上下级关系，不能删除");
        }
        if (positionMapper.countOrgPositionByPositionId(id) > 0)
        {
            throw new ServiceException("岗位存在组织归属记录，不能删除");
        }
        Position del = new Position();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        positionMapper.deleteById(del);
    }

    private Position requireExisting(Long companyId, Long id)
    {
        Position position = id == null ? null : positionMapper.selectById(id);
        if (position == null || (position.getCompanyId() != null && !companyId.equals(position.getCompanyId())))
        {
            throw new ServiceException("岗位不存在");
        }
        return position;
    }

    private void validateReferences(Long companyId, Position position)
    {
        validateCategoryAndJob(companyId, position.getJobCategoryId(), position.getJobId());
        validateJobLevel(companyId, position.getJobLevelId());
        validateJobGrade(companyId, position.getJobGradeId());
    }

    private void validateCategoryAndJob(Long companyId, Long jobCategoryId, Long jobId)
    {
        if (jobCategoryId == null)
        {
            if (jobId != null) throw new ServiceException("选择职务前必须先选择职务类别");
            return;
        }
        JobCategory category = jobCategoryMapper.selectById(jobCategoryId);
        if (category == null || !STATUS_ACTIVE.equals(category.getStatus())
                || (category.getCompanyId() != null && !companyId.equals(category.getCompanyId())))
        {
            throw new ServiceException("职务类别不存在或已停用");
        }
        if (jobId == null) return;
        Job job = jobMapper.selectById(jobId);
        if (job == null || !STATUS_ACTIVE.equals(job.getStatus())
                || (job.getCompanyId() != null && !companyId.equals(job.getCompanyId())))
        {
            throw new ServiceException("职务不存在或已停用");
        }
        if (!Objects.equals(jobCategoryId, job.getJobCategoryId()))
        {
            throw new ServiceException("职务不属于所选职务类别");
        }
    }

    private void validateJobLevel(Long companyId, Long jobLevelId)
    {
        if (jobLevelId == null) return;
        JobLevel level = jobLevelMapper.selectById(jobLevelId);
        if (level == null || !STATUS_ACTIVE.equals(level.getStatus())
                || (level.getCompanyId() != null && !companyId.equals(level.getCompanyId())))
        {
            throw new ServiceException("职级不存在或已停用");
        }
    }

    private void validateJobGrade(Long companyId, Long jobGradeId)
    {
        if (jobGradeId == null) return;
        JobGrade grade = jobGradeMapper.selectById(jobGradeId);
        if (grade == null || !STATUS_ACTIVE.equals(grade.getStatus())
                || (grade.getCompanyId() != null && !companyId.equals(grade.getCompanyId())))
        {
            throw new ServiceException("职等不存在或已停用");
        }
    }

    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null) throw new ServiceException("操作人不能为空");
        return String.valueOf(operatorId);
    }
}
