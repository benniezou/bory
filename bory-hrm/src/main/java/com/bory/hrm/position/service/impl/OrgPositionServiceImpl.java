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
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.position.domain.HrOrgPosition;
import com.bory.hrm.position.mapper.HrOrgPositionMapper;
import com.bory.hrm.position.service.IOrgPositionService;
import com.bory.hrm.support.HrmCompanyContext;

/**
 * 组织岗位编制服务实现（标准分页 CRUD，薄封装 Mapper 直编）。
 * <p>
 * create 校验顺序（Ruling T）：approvedHeadcount（null 视为 0）不得为负 →
 * org 必须存在且 ACTIVE 且属本公司 → 直接落库。唯一性(u org, position, effective_start)
 * 不做 selectCount 预检，依赖 DB uk_org_position，捕获 DuplicateKeyException 翻译为业务异常。
 * update 中 orgId/positionId/effectiveStart 冻结：不读入参、沿用库中原值，仅允许
 * approvedHeadcount/warningHeadcount/effectiveEnd/status。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class OrgPositionServiceImpl implements IOrgPositionService
{
    /** 新增默认状态 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final HrOrgPositionMapper orgPositionMapper;

    private final HrOrgMapper orgMapper;

    private final HrmCompanyContext companyContext;

    public OrgPositionServiceImpl(HrOrgPositionMapper orgPositionMapper,
                                  HrOrgMapper orgMapper,
                                  HrmCompanyContext companyContext)
    {
        this.orgPositionMapper = orgPositionMapper;
        this.orgMapper = orgMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<HrOrgPosition> selectPage(Page<HrOrgPosition> page, HrOrgPosition query)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrgPosition q = query == null ? new HrOrgPosition() : query;
        LambdaQueryWrapper<HrOrgPosition> wrapper = Wrappers.<HrOrgPosition>lambdaQuery()
                .eq(HrOrgPosition::getCompanyId, companyId)
                .eq(q.getOrgId() != null, HrOrgPosition::getOrgId, q.getOrgId())
                .eq(q.getPositionId() != null, HrOrgPosition::getPositionId, q.getPositionId())
                .eq(StringUtils.hasText(q.getStatus()), HrOrgPosition::getStatus, q.getStatus())
                .orderByDesc(HrOrgPosition::getEffectiveStart)
                .orderByDesc(HrOrgPosition::getId);
        return orgPositionMapper.selectPage(page, wrapper);
    }

    @Override
    public HrOrgPosition getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrgPosition orgPosition = id == null ? null : orgPositionMapper.selectById(id);
        if (orgPosition == null
                || (orgPosition.getCompanyId() != null && !companyId.equals(orgPosition.getCompanyId())))
        {
            throw new ServiceException("组织岗位编制不存在");
        }
        return orgPosition;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrgPosition create(HrOrgPosition orgPosition, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        // Ruling T：先人数（null 视为 0），再组织；唯一性交给 DB 唯一键
        int approvedHeadcount = orgPosition.getApprovedHeadcount() == null
                ? 0 : orgPosition.getApprovedHeadcount();
        if (approvedHeadcount < 0)
        {
            throw new ServiceException("编制人数不能为负");
        }
        if (orgPosition.getEffectiveStart() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        if (orgPosition.getEffectiveEnd() != null
                && orgPosition.getEffectiveEnd().isBefore(orgPosition.getEffectiveStart()))
        {
            throw new ServiceException("失效日期早于生效日期");
        }
        Long companyId = companyContext.getCompanyId();
        HrOrg org = orgPosition.getOrgId() == null ? null : orgMapper.selectById(orgPosition.getOrgId());
        if (org == null || !STATUS_ACTIVE.equals(org.getStatus())
                || (org.getCompanyId() != null && !companyId.equals(org.getCompanyId())))
        {
            throw new ServiceException("组织不存在或已停用");
        }
        orgPosition.setId(null);
        orgPosition.setCompanyId(companyId);
        orgPosition.setApprovedHeadcount(approvedHeadcount);
        if (orgPosition.getStatus() == null)
        {
            orgPosition.setStatus(STATUS_ACTIVE);
        }
        // Ruling L：BIGINT 审计列显式落数字串操作人
        orgPosition.setCreateBy(operator);
        orgPosition.setUpdateBy(operator);
        try
        {
            orgPositionMapper.insert(orgPosition);
        }
        catch (DuplicateKeyException e)
        {
            // uk_org_position(org_id, position_id, effective_start) 唯一冲突
            throw new ServiceException("该组织岗位编制已存在");
        }
        return orgPosition;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrgPosition update(HrOrgPosition orgPosition, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (orgPosition.getId() == null)
        {
            throw new ServiceException("组织岗位编制ID不能为空");
        }
        Long companyId = companyContext.getCompanyId();
        HrOrgPosition existing = orgPositionMapper.selectById(orgPosition.getId());
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("组织岗位编制不存在");
        }
        // 禁改 orgId/positionId/effectiveStart（uk_org_position 组成）：不读入参，沿用库中原值；
        // 只允许 approvedHeadcount/warningHeadcount/effectiveEnd/status
        Integer approvedHeadcount = orgPosition.getApprovedHeadcount();
        if (approvedHeadcount != null)
        {
            if (approvedHeadcount < 0)
            {
                throw new ServiceException("编制人数不能为负");
            }
            existing.setApprovedHeadcount(approvedHeadcount);
        }
        if (orgPosition.getEffectiveEnd() != null
                && orgPosition.getEffectiveEnd().isBefore(existing.getEffectiveStart()))
        {
            throw new ServiceException("失效日期早于生效日期");
        }
        // effectiveEnd/warningHeadcount 实体声明 ALWAYS：传 null 即清空
        existing.setWarningHeadcount(orgPosition.getWarningHeadcount());
        existing.setEffectiveEnd(orgPosition.getEffectiveEnd());
        if (StringUtils.hasText(orgPosition.getStatus()))
        {
            existing.setStatus(orgPosition.getStatus());
        }
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        orgPositionMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        HrOrgPosition existing = id == null ? null : orgPositionMapper.selectById(id);
        if (existing == null
                || (existing.getCompanyId() != null && !companyId.equals(existing.getCompanyId())))
        {
            throw new ServiceException("组织岗位编制不存在");
        }
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrOrgPosition del = new HrOrgPosition();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        orgPositionMapper.deleteById(del);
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
