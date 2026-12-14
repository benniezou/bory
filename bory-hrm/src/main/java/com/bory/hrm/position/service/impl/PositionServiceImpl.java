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
import com.bory.hrm.position.domain.HrJobLevel;
import com.bory.hrm.position.domain.HrPosition;
import com.bory.hrm.position.mapper.HrJobLevelMapper;
import com.bory.hrm.position.mapper.HrPositionMapper;
import com.bory.hrm.position.service.IPositionService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 岗位服务实现（标准分页 CRUD，薄封装 Mapper 直编）。
 * <p>
 * positionCode 冻结：update 先留存库中原值、白名单覆写后强制写回。
 * 引用校验：jobLevelId 非空时须指向存在且 ACTIVE 的职级（getInfo/create/update 同口径）；
 * parentPositionId 非空时须存在（本公司）且不得为自身。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)，
 * update/remove 同时显式推进 update_time。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class PositionServiceImpl implements IPositionService
{
    /** 生效中的职级才允许被岗位引用 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrPositionMapper positionMapper;

    private final HrJobLevelMapper jobLevelMapper;

    private final HrmCompanyContext companyContext;

    public PositionServiceImpl(HrPositionMapper positionMapper,
                               HrJobLevelMapper jobLevelMapper,
                               HrmCompanyContext companyContext)
    {
        this.positionMapper = positionMapper;
        this.jobLevelMapper = jobLevelMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrPosition> selectPage(Page<HrPosition> page, HrPosition query)
    {
        Long companyId = companyContext.getCompanyId();
        HrPosition q = query == null ? new HrPosition() : query;
        LambdaQueryWrapper<HrPosition> wrapper = Wrappers.<HrPosition>lambdaQuery()
                .eq(HrPosition::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getPositionName()), HrPosition::getPositionName, q.getPositionName())
                .like(StringUtils.hasText(q.getPositionCode()), HrPosition::getPositionCode, q.getPositionCode())
                .eq(StringUtils.hasText(q.getStatus()), HrPosition::getStatus, q.getStatus())
                .orderByAsc(HrPosition::getPositionCode)
                .orderByAsc(HrPosition::getId);
        return positionMapper.selectPage(page, wrapper);
    }

    @Override
    public HrPosition getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrPosition position = id == null ? null : positionMapper.selectById(id);
        if (position == null || (position.getCompanyId() != null && !companyId.equals(position.getCompanyId())))
        {
            throw new ServiceException("岗位不存在");
        }
        // brief：getInfo 校验默认职级存在且 ACTIVE（与 create/update 同口径）
        validateJobLevel(companyId, position.getJobLevelId());
        return position;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrPosition create(HrPosition position, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        validateJobLevel(companyId, position.getJobLevelId());
        validateParentPosition(companyId, position.getParentPositionId(), null);
        position.setId(null);
        position.setCompanyId(companyId);
        if (position.getQualificationRequired() == null)
        {
            position.setQualificationRequired(0);
        }
        if (position.getStatus() == null)
        {
            position.setStatus(STATUS_ACTIVE);
        }
        // Ruling L：BIGINT 审计列显式落数字串操作人
        position.setCreateBy(operator);
        position.setUpdateBy(operator);
        try
        {
            positionMapper.insert(position);
        }
        catch (DuplicateKeyException e)
        {
            // uk_position_code(company_id, position_code) 唯一冲突
            throw new ServiceException("岗位编码已存在，禁止重复创建");
        }
        return position;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrPosition update(HrPosition position, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (position.getId() == null)
        {
            throw new ServiceException("岗位ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrPosition existing = positionMapper.selectById(position.getId());
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("岗位不存在");
        }
        validateJobLevel(companyId, position.getJobLevelId());
        validateParentPosition(companyId, position.getParentPositionId(), existing.getId());
        // 禁改 positionCode：先留存库中原值，白名单覆写后强制写回
        String positionCode = existing.getPositionCode();
        existing.setPositionName(position.getPositionName());
        existing.setPositionCategory(position.getPositionCategory());
        existing.setJobLevelId(position.getJobLevelId());
        existing.setParentPositionId(position.getParentPositionId());
        existing.setDescription(position.getDescription());
        if (position.getQualificationRequired() != null)
        {
            existing.setQualificationRequired(position.getQualificationRequired());
        }
        if (StringUtils.hasText(position.getStatus()))
        {
            existing.setStatus(position.getStatus());
        }
        existing.setRemark(position.getRemark());
        existing.setPositionCode(positionCode);
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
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
        HrPosition existing = id == null ? null : positionMapper.selectById(id);
        if (existing == null || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("岗位不存在");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrPosition del = new HrPosition();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        positionMapper.deleteById(del);
    }

    /** 默认职级校验：非空时须存在、ACTIVE 且属本公司（companyId 为空的历史数据不阻断）。 */
    private void validateJobLevel(Long companyId, Long jobLevelId)
    {
        if (jobLevelId == null)
        {
            return;
        }
        HrJobLevel level = jobLevelMapper.selectById(jobLevelId);
        if (level == null || !STATUS_ACTIVE.equals(level.getStatus())
                || (level.getCompanyId() != null && !companyId.equals(level.getCompanyId())))
        {
            throw new ServiceException("职级不存在或已停用");
        }
    }

    /** 上级岗位校验：非空时须存在、属本公司且不得为自身（selfId 为空表示新增场景）。 */
    private void validateParentPosition(Long companyId, Long parentPositionId, Long selfId)
    {
        if (parentPositionId == null)
        {
            return;
        }
        HrPosition parent = positionMapper.selectById(parentPositionId);
        if (parent == null || (parent.getCompanyId() != null && !companyId.equals(parent.getCompanyId())))
        {
            throw new ServiceException("上级岗位不存在");
        }
        if (Objects.equals(parentPositionId, selfId))
        {
            throw new ServiceException("上级岗位不能为自身");
        }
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
