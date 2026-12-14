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
import com.bory.hrm.position.domain.HrJobLevel;
import com.bory.hrm.position.mapper.HrJobLevelMapper;
import com.bory.hrm.position.service.IJobLevelService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 职级服务实现（标准分页 CRUD，薄封装 Mapper 直编）。
 * <p>
 * 审计口径（Ruling L）：hr_job_level 的 create_by/update_by 为 BIGINT 而 BaseEntity 为 String，
 * 写库前显式落 String.valueOf(operatorId)，update/remove 同时显式推进 update_time；
 * operatorId 为空一律拒绝，避免 MetaObjectHandler 兜底写入账号名撞 1366。
 * levelCode 冻结：update 先留存库中原值、白名单覆写后强制写回。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class JobLevelServiceImpl implements IJobLevelService
{
    /** 新增默认状态 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrJobLevelMapper jobLevelMapper;

    private final HrmCompanyContext companyContext;

    public JobLevelServiceImpl(HrJobLevelMapper jobLevelMapper, HrmCompanyContext companyContext)
    {
        this.jobLevelMapper = jobLevelMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrJobLevel> selectPage(Page<HrJobLevel> page, HrJobLevel query)
    {
        Long companyId = companyContext.getCompanyId();
        HrJobLevel q = query == null ? new HrJobLevel() : query;
        LambdaQueryWrapper<HrJobLevel> wrapper = Wrappers.<HrJobLevel>lambdaQuery()
                .eq(HrJobLevel::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getLevelName()), HrJobLevel::getLevelName, q.getLevelName())
                .like(StringUtils.hasText(q.getLevelCode()), HrJobLevel::getLevelCode, q.getLevelCode())
                .eq(StringUtils.hasText(q.getStatus()), HrJobLevel::getStatus, q.getStatus())
                .orderByAsc(HrJobLevel::getLevelRank)
                .orderByAsc(HrJobLevel::getId);
        return jobLevelMapper.selectPage(page, wrapper);
    }

    @Override
    public HrJobLevel getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrJobLevel level = id == null ? null : jobLevelMapper.selectById(id);
        if (level == null || (level.getCompanyId() != null && !companyId.equals(level.getCompanyId())))
        {
            throw new ServiceException("职级不存在");
        }
        return level;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrJobLevel create(HrJobLevel jobLevel, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        jobLevel.setId(null);
        jobLevel.setCompanyId(companyId);
        if (jobLevel.getLevelRank() == null)
        {
            jobLevel.setLevelRank(0);
        }
        if (jobLevel.getStatus() == null)
        {
            jobLevel.setStatus(STATUS_ACTIVE);
        }
        // Ruling L：BIGINT 审计列显式落数字串操作人
        jobLevel.setCreateBy(operator);
        jobLevel.setUpdateBy(operator);
        try
        {
            jobLevelMapper.insert(jobLevel);
        }
        catch (DuplicateKeyException e)
        {
            // uk_job_level(company_id, level_code) 唯一冲突
            throw new ServiceException("职级编码已存在，禁止重复创建");
        }
        return jobLevel;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrJobLevel update(HrJobLevel jobLevel, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (jobLevel.getId() == null)
        {
            throw new ServiceException("职级ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrJobLevel existing = jobLevelMapper.selectById(jobLevel.getId());
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职级不存在");
        }
        // 禁改 levelCode：先留存库中原值，白名单覆写后强制写回
        String levelCode = existing.getLevelCode();
        existing.setLevelName(jobLevel.getLevelName());
        if (jobLevel.getLevelRank() != null)
        {
            existing.setLevelRank(jobLevel.getLevelRank());
        }
        if (StringUtils.hasText(jobLevel.getStatus()))
        {
            existing.setStatus(jobLevel.getStatus());
        }
        existing.setRemark(jobLevel.getRemark());
        existing.setLevelCode(levelCode);
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        jobLevelMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrJobLevel existing = id == null ? null : jobLevelMapper.selectById(id);
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("职级不存在");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrJobLevel del = new HrJobLevel();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        jobLevelMapper.deleteById(del);
    }

    /**
     * 操作人必填：operatorId 为空时若放任 BoryMetaObjectHandler 兜底，
     * 会向 hr_* 的 BIGINT 审计列写账号名（如 'admin'），触发 MySQL 1366。
     */
    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        return String.valueOf(operatorId);
    }
}
