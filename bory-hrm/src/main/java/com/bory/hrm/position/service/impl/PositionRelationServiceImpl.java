package com.bory.hrm.position.service.impl;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.domain.PositionRelation;
import com.bory.hrm.position.mapper.PositionMapper;
import com.bory.hrm.position.mapper.PositionRelationMapper;
import com.bory.hrm.position.service.IPositionRelationService;
import com.bory.hrm.support.CompanyContext;

/**
 * 岗位上下级关系服务实现（标准分页 CRUD，薄封装 Mapper 直编）。
 * <p>
 * create 校验顺序：操作人 → 父子岗位必填且不得相同 → 父子岗位存在且属本公司 →
 * 生效日期必填且失效日期不早于生效日期 → ACTIVE 时校验同父子同类型期间不重叠（半开区间
 * {@code [start, end)}）及 REPORT_TO 不成环 → 落库；DB 唯一键
 * uk_position_relation(parent, child, relation_type, effective_start_date) 冲突翻译为业务异常。
 * update 冻结 parentPositionId/childPositionId/relationType/effectiveStartDate：
 * 不读入参、沿用库中原值，仅允许 effectiveEndDate/status/remark。
 * 审计口径（Ruling L）：BIGINT 审计列显式落 String.valueOf(operatorId)。
 * </p>
 *
 * @author bory
 * @date 2026-12-25
 */
@Service
public class PositionRelationServiceImpl implements IPositionRelationService
{
    /** 新增默认状态 */
    private static final String STATUS_ACTIVE = "ACTIVE";

    /** 新增默认关系类型 */
    private static final String TYPE_REPORT_TO = "REPORT_TO";

    private final PositionRelationMapper relationMapper;

    private final PositionMapper positionMapper;

    private final CompanyContext companyContext;

    public PositionRelationServiceImpl(PositionRelationMapper relationMapper,
                                       PositionMapper positionMapper,
                                       CompanyContext companyContext)
    {
        this.relationMapper = relationMapper;
        this.positionMapper = positionMapper;
        this.companyContext = companyContext;
    }

    @Override
    public Page<PositionRelation> selectPage(Page<PositionRelation> page, PositionRelation query)
    {
        Long companyId = companyContext.getCompanyId();
        PositionRelation q = query == null ? new PositionRelation() : query;
        LambdaQueryWrapper<PositionRelation> wrapper = Wrappers.<PositionRelation>lambdaQuery()
                .eq(PositionRelation::getCompanyId, companyId)
                .eq(q.getParentPositionId() != null, PositionRelation::getParentPositionId, q.getParentPositionId())
                .eq(q.getChildPositionId() != null, PositionRelation::getChildPositionId, q.getChildPositionId())
                .eq(StringUtils.hasText(q.getRelationType()), PositionRelation::getRelationType, q.getRelationType())
                .eq(StringUtils.hasText(q.getStatus()), PositionRelation::getStatus, q.getStatus())
                .orderByDesc(PositionRelation::getEffectiveStartDate)
                .orderByDesc(PositionRelation::getId);
        return relationMapper.selectPage(page, wrapper);
    }

    @Override
    public List<PositionRelation> listByPosition(Long positionId)
    {
        if (positionId == null) throw new ServiceException("岗位ID不能为空");
        Long companyId = companyContext.getCompanyId();
        validatePosition(companyId, positionId);
        LambdaQueryWrapper<PositionRelation> wrapper = Wrappers.<PositionRelation>lambdaQuery()
                .eq(PositionRelation::getCompanyId, companyId)
                .and(w -> w.eq(PositionRelation::getParentPositionId, positionId)
                        .or().eq(PositionRelation::getChildPositionId, positionId))
                .orderByDesc(PositionRelation::getEffectiveStartDate)
                .orderByDesc(PositionRelation::getId);
        return relationMapper.selectList(wrapper);
    }

    @Override
    public PositionRelation getInfo(Long id)
    {
        return requireExisting(companyContext.getCompanyId(), id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PositionRelation create(PositionRelation relation, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        Long parentId = relation.getParentPositionId();
        Long childId = relation.getChildPositionId();
        if (parentId == null || childId == null)
        {
            throw new ServiceException("上级岗位和下级岗位不能为空");
        }
        if (Objects.equals(parentId, childId))
        {
            throw new ServiceException("上级岗位和下级岗位不能为同一岗位");
        }
        validatePosition(companyId, parentId);
        validatePosition(companyId, childId);
        String relationType = StringUtils.hasText(relation.getRelationType())
                ? relation.getRelationType().trim() : TYPE_REPORT_TO;
        String status = StringUtils.hasText(relation.getStatus()) ? relation.getStatus() : STATUS_ACTIVE;
        LocalDate start = relation.getEffectiveStartDate();
        LocalDate end = relation.getEffectiveEndDate();
        if (start == null) throw new ServiceException("生效日期不能为空");
        if (end != null && end.isBefore(start)) throw new ServiceException("失效日期早于生效日期");
        if (STATUS_ACTIVE.equals(status))
        {
            List<PositionRelation> active = loadActive(companyId, relationType);
            validateNoOverlap(active, null, parentId, childId, start, end);
            if (TYPE_REPORT_TO.equals(relationType) && hasPath(active, childId, parentId, null))
            {
                throw new ServiceException("岗位上下级关系不能形成环");
            }
        }
        relation.setId(null);
        relation.setCompanyId(companyId);
        relation.setRelationType(relationType);
        relation.setStatus(status);
        // Ruling L：BIGINT 审计列显式落数字串操作人
        relation.setCreateBy(operator);
        relation.setUpdateBy(operator);
        try
        {
            relationMapper.insert(relation);
        }
        catch (DuplicateKeyException e)
        {
            // uk_position_relation(parent_position_id, child_position_id, relation_type, effective_start_date)
            throw new ServiceException("相同生效日期的岗位上下级关系已存在");
        }
        return relation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PositionRelation update(PositionRelation relation, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (relation.getId() == null) throw new ServiceException("岗位上下级关系ID不能为空");
        Long companyId = companyContext.getCompanyId();
        PositionRelation existing = requireExisting(companyId, relation.getId());
        // 禁改 parentPositionId/childPositionId/relationType/effectiveStartDate：不读入参，沿用库中原值
        LocalDate start = existing.getEffectiveStartDate();
        LocalDate end = relation.getEffectiveEndDate();
        if (end != null && end.isBefore(start))
        {
            throw new ServiceException("失效日期早于生效日期");
        }
        String status = StringUtils.hasText(relation.getStatus()) ? relation.getStatus() : existing.getStatus();
        String relationType = existing.getRelationType();
        if (STATUS_ACTIVE.equals(status))
        {
            List<PositionRelation> active = loadActive(companyId, relationType);
            validateNoOverlap(active, existing.getId(), existing.getParentPositionId(),
                    existing.getChildPositionId(), start, end);
            if (TYPE_REPORT_TO.equals(relationType)
                    && hasPath(active, existing.getChildPositionId(), existing.getParentPositionId(), existing.getId()))
            {
                throw new ServiceException("岗位上下级关系不能形成环");
            }
        }
        // effectiveEndDate/remark 实体声明 ALWAYS：传 null 即清空
        existing.setEffectiveEndDate(end);
        existing.setStatus(status);
        existing.setRemark(relation.getRemark());
        // Ruling L：update 路径只写 update_by 并显式推进 update_time
        existing.setUpdateBy(operator);
        existing.setGmtModified(new Date());
        relationMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        Long companyId = companyContext.getCompanyId();
        requireExisting(companyId, id);
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        PositionRelation del = new PositionRelation();
        del.setId(id);
        del.setUpdateBy(operator);
        del.setGmtModified(new Date());
        relationMapper.deleteById(del);
    }

    private PositionRelation requireExisting(Long companyId, Long id)
    {
        PositionRelation relation = id == null ? null : relationMapper.selectById(id);
        if (relation == null || (relation.getCompanyId() != null && !companyId.equals(relation.getCompanyId())))
        {
            throw new ServiceException("岗位上下级关系不存在");
        }
        return relation;
    }

    private void validatePosition(Long companyId, Long positionId)
    {
        Position position = positionMapper.selectById(positionId);
        if (position == null || (position.getCompanyId() != null && !companyId.equals(position.getCompanyId())))
        {
            throw new ServiceException("岗位不存在");
        }
    }

    private List<PositionRelation> loadActive(Long companyId, String relationType)
    {
        LambdaQueryWrapper<PositionRelation> wrapper = Wrappers.<PositionRelation>lambdaQuery()
                .eq(PositionRelation::getCompanyId, companyId)
                .eq(PositionRelation::getRelationType, relationType)
                .eq(PositionRelation::getStatus, STATUS_ACTIVE);
        List<PositionRelation> list = relationMapper.selectList(wrapper);
        return list == null ? List.of() : list;
    }

    /** ACTIVE 关系同父子同类型的生效期间 [start, end) 不得重叠；excludeId 用于 update 排除自身。 */
    private static void validateNoOverlap(List<PositionRelation> active, Long excludeId,
                                          Long parentId, Long childId, LocalDate start, LocalDate end)
    {
        for (PositionRelation r : active)
        {
            if (excludeId != null && excludeId.equals(r.getId())) continue;
            if (Objects.equals(parentId, r.getParentPositionId())
                    && Objects.equals(childId, r.getChildPositionId())
                    && overlaps(r.getEffectiveStartDate(), r.getEffectiveEndDate(), start, end))
            {
                throw new ServiceException("该岗位上下级关系在所选生效期间内已存在");
            }
        }
    }

    /** 半开区间 [aStart, aEnd) 与 [bStart, bEnd) 是否相交；NULL 视为长期有效（无上界）。 */
    private static boolean overlaps(LocalDate aStart, LocalDate aEnd, LocalDate bStart, LocalDate bEnd)
    {
        boolean aEndsAfterBStart = aEnd == null || aEnd.isAfter(bStart);
        boolean bEndsAfterAStart = bEnd == null || bEnd.isAfter(aStart);
        return aEndsAfterBStart && bEndsAfterAStart;
    }

    /** 判断 ACTIVE 关系图中是否存在 from → to 的路径（BFS），用于新增/重启用时的成环校验。 */
    private static boolean hasPath(List<PositionRelation> active, Long from, Long to, Long excludeId)
    {
        Map<Long, List<Long>> adjacency = new HashMap<>();
        for (PositionRelation r : active)
        {
            if (excludeId != null && excludeId.equals(r.getId())) continue;
            adjacency.computeIfAbsent(r.getParentPositionId(), k -> new ArrayList<>()).add(r.getChildPositionId());
        }
        Deque<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(from);
        visited.add(from);
        while (!queue.isEmpty())
        {
            Long current = queue.poll();
            if (Objects.equals(current, to)) return true;
            for (Long next : adjacency.getOrDefault(current, List.of()))
            {
                if (visited.add(next)) queue.add(next);
            }
        }
        return false;
    }

    /**
     * 操作人必填：operatorId 为空时若放任 BoryMetaObjectHandler 兜底，
     * 会向 hr_* 的 BIGINT 审计列写账号名（如 'admin'），触发 MySQL 1366。
     */
    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null) throw new ServiceException("操作人不能为空");
        return String.valueOf(operatorId);
    }
}
