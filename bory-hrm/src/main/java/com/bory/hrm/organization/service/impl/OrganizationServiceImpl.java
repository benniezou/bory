package com.bory.hrm.organization.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.domain.HrOrgChangeLog;
import com.bory.hrm.organization.domain.HrOrgClosure;
import com.bory.hrm.organization.domain.HrOrgStructureLock;
import com.bory.hrm.organization.mapper.HrOrgChangeLogMapper;
import com.bory.hrm.organization.mapper.HrOrgClosureMapper;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.organization.mapper.HrOrgStructureLockMapper;
import com.bory.hrm.organization.service.IOrganizationService;
import com.bory.hrm.organization.support.OrgClosureSupport;
import com.bory.hrm.organization.support.OrgClosureSupport.ClosureRow;
import com.bory.hrm.person.domain.HrEmployeeAssignment;
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.support.HrmCompanyContext;
import com.bory.system.domain.OrgReferenceCounts;
import com.bory.system.organization.IOrgReferenceService;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * 组织域服务实现（spec §5.1）。
 * <p>
 * 并发模型：所有结构变更（建根/建/移/启停/删）先对 hr_org_structure_lock 的公司行
 * SELECT ... FOR UPDATE，在同一事务内完成「版本 CAS → 数据写入 → 闭包维护 → 审计落库」；
 * 任一步失败整体回滚（含闭包重建与审计）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class OrganizationServiceImpl implements IOrganizationService
{
    /** 状态合法值：停用≠删除 */
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_INACTIVE = "INACTIVE";
    private static final String ROOT_ORG_TYPE = "COMPANY";
    private static final String ROOT_ORG_NAME = "总公司";
    private static final String ORG_TYPE_DEPARTMENT = "DEPARTMENT";
    private static final String ORG_TYPE_DEPT_ALIAS = "DEPT";
    private static final Set<String> ALLOWED_ORG_TYPES = Set.of(
            "COMPANY", "FACTORY", "DIVISION", "DEPARTMENT",
            "WORKSHOP", "TEAM", "PRODUCTION_LINE", "OTHER");
    private static final Pattern ORG_CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    /**
     * 审计快照序列化器（Ruling C 补遗口径）。
     * 冻结实体含 LocalDate；Jackson 3 的 java.time 支持已内建于 databind（3.x 无
     * findAndRegisterModules()），普通 ObjectMapper 即可序列化 LocalDate。
     * 时区固定 GMT+8（BORY 时间口径为北京时间），避免快照里出现 UTC 日期。
     * 静态常量：快照只写不改，不随请求状态变化，无需注入。
     */
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .defaultTimeZone(TimeZone.getTimeZone("GMT+8"))
            .build();

    private final HrOrgMapper orgMapper;

    private final HrOrgClosureMapper closureMapper;

    private final HrOrgStructureLockMapper lockMapper;

    private final HrOrgChangeLogMapper changeLogMapper;

    private final HrEmployeeAssignmentMapper assignmentMapper;

    private final HrmCompanyContext companyContext;

    private final IOrgReferenceService orgReferenceService;

    public OrganizationServiceImpl(HrOrgMapper orgMapper,
                                   HrOrgClosureMapper closureMapper,
                                   HrOrgStructureLockMapper lockMapper,
                                   HrOrgChangeLogMapper changeLogMapper,
                                   HrEmployeeAssignmentMapper assignmentMapper,
                                   HrmCompanyContext companyContext,
                                   IOrgReferenceService orgReferenceService)
    {
        this.orgMapper = orgMapper;
        this.closureMapper = closureMapper;
        this.lockMapper = lockMapper;
        this.changeLogMapper = changeLogMapper;
        this.assignmentMapper = assignmentMapper;
        this.companyContext = companyContext;
        this.orgReferenceService = orgReferenceService;
    }

    @Override
    public Page<HrOrg> selectPage(Page<HrOrg> page, HrOrg query)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrg q = query == null ? new HrOrg() : query;
        LambdaQueryWrapper<HrOrg> wrapper = Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId)
                .like(StringUtils.hasText(q.getOrgName()), HrOrg::getOrgName, q.getOrgName())
                .eq(StringUtils.hasText(q.getOrgType()), HrOrg::getOrgType, q.getOrgType())
                .eq(StringUtils.hasText(q.getStatus()), HrOrg::getStatus, q.getStatus())
                .orderByAsc(HrOrg::getSortOrder)
                .orderByAsc(HrOrg::getId);
        return orgMapper.selectPage(page, wrapper);
    }

    @Override
    public List<HrOrg> listTree()
    {
        Long companyId = companyContext.getCompanyId();
        // @TableLogic 自动追加 del_flag='0'；排序即同级展示顺序
        List<HrOrg> all = orgMapper.selectList(Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId)
                .orderByAsc(HrOrg::getSortOrder)
                .orderByAsc(HrOrg::getId));
        Map<Long, HrOrg> index = new LinkedHashMap<>(Math.max(all.size(), 1));
        for (HrOrg org : all)
        {
            index.put(org.getId(), org);
        }
        List<HrOrg> roots = new ArrayList<>();
        for (HrOrg org : all)
        {
            HrOrg parent = org.getParentId() == null ? null : index.get(org.getParentId());
            if (parent == null)
            {
                // 根组织（parentId=NULL）；异常数据（父不可见/已删）也按根返回，避免节点丢失
                roots.add(org);
                continue;
            }
            if (parent.getChildren() == null)
            {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(org);
        }
        return roots;
    }

    @Override
    public HrOrg getInfo(Long id)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrg org = id == null ? null : orgMapper.selectById(id);
        if (org == null || !companyId.equals(org.getCompanyId()))
        {
            throw new ServiceException("组织不存在");
        }
        return org;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrg createRoot(Long operatorId)
    {
        Long companyId = companyContext.getCompanyId();
        lockMapper.insertIgnore(companyId);
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (lock == null)
        {
            throw new ServiceException("结构锁初始化失败");
        }
        if (lock.getRootOrgId() != null)
        {
            throw new ServiceException("根组织已存在，禁止重复创建");
        }
        HrOrg org = new HrOrg();
        org.setCompanyId(companyId);
        org.setParentId(null);
        org.setOrgType(ROOT_ORG_TYPE);
        org.setOrgName(ROOT_ORG_NAME);
        org.setSortOrder(0);
        org.setEffectiveStart(LocalDate.now());
        org.setStatus(STATUS_ACTIVE);
        org.setShowInOrg(1);
        org.setIsAccountingOrg(0);
        org.setOrgCode(temporaryCode());
        applyCreateAudit(org, operatorId);
        orgMapper.insert(org);
        finalizeOrgCode(org);
        closureMapper.batchInsert(companyId, List.of(new ClosureRow(org.getId(), org.getId(), 0)));
        lockMapper.registerRoot(companyId, org.getId());
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, org.getId(), "CREATE_ROOT", null, toJsonOrNull(org), operatorId);
        return org;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrg create(HrOrg org, Long expectedVersion, Long operatorId)
    {
        Long companyId = companyContext.getCompanyId();
        lockMapper.insertIgnore(companyId);
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (lock == null)
        {
            throw new ServiceException("结构锁初始化失败");
        }
        if (lock.getRootOrgId() == null)
        {
            throw new ServiceException("尚未创建根组织，请先创建根组织");
        }
        checkExpectedVersion(lock, expectedVersion);
        HrOrg parent = org.getParentId() == null ? null : orgMapper.selectById(org.getParentId());
        if (parent == null || !STATUS_ACTIVE.equals(parent.getStatus())
                || (parent.getCompanyId() != null && !companyId.equals(parent.getCompanyId())))
        {
            throw new ServiceException("父组织不存在或已停用");
        }
        String orgName = normalizeOrgName(org.getOrgName());
        String orgType = normalizeOrgType(org.getOrgType());
        String requestedOrgCode = trimToNull(org.getOrgCode());
        checkOrgCodeAvailable(companyId, requestedOrgCode, null);
        checkOrgNameUnique(companyId, parent.getId(), orgName, null);
        org.setId(null);
        org.setCompanyId(companyId);
        org.setOrgName(orgName);
        org.setOrgType(orgType);
        if (org.getSortOrder() == null)
        {
            org.setSortOrder(0);
        }
        if (org.getStatus() == null)
        {
            org.setStatus(STATUS_ACTIVE);
        }
        if (org.getEffectiveStart() == null)
        {
            org.setEffectiveStart(LocalDate.now());
        }
        if (org.getShowInOrg() == null)
        {
            org.setShowInOrg(1);
        }
        if (org.getIsAccountingOrg() == null)
        {
            org.setIsAccountingOrg(0);
        }
        org.setOrgCode(requestedOrgCode != null ? requestedOrgCode : temporaryCode());
        applyCreateAudit(org, operatorId);
        try
        {
            orgMapper.insert(org);
            if (requestedOrgCode == null)
            {
                finalizeOrgCode(org);
            }
        }
        catch (DuplicateKeyException e)
        {
            // 唯一键 uk_hr_org_company_code 覆盖逻辑删除行：预检看不见的已删编码/并发抢占在此兜底为业务错误
            if (requestedOrgCode != null)
            {
                throw new ServiceException("组织编码已存在：" + requestedOrgCode);
            }
            throw new ServiceException("组织编码生成冲突，请重试");
        }
        List<ClosureRow> parentRows = closureMapper.selectAncestorRows(companyId, parent.getId());
        closureMapper.batchInsert(companyId, OrgClosureSupport.buildRowsForNewOrg(parentRows, org.getId()));
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, org.getId(), "CREATE", null, toJsonOrNull(org), operatorId);
        return org;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HrOrg update(HrOrg org, Long expectedVersion, Long operatorId)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        // spec §5.1：普通「改」同样校验 structureVersion（Ruling H）
        checkExpectedVersion(lock, expectedVersion);
        HrOrg existing = requireOrg(companyId, org.getId());
        String beforeSnapshot = toJsonOrNull(existing);
        // orgCode / orgType / parentId / status 冻结：与 orgCode 同口径沿用库中原值——
        // orgCode 服务端/创建时生成后不可改；orgType 是编码前缀与分类语义，不允许常规编辑改类型；
        // parentId 变更走 move、status 变更走 changeStatus（各自审计与版本口径）
        String newOrgName = normalizeOrgName(org.getOrgName() == null ? existing.getOrgName() : org.getOrgName());
        if (existing.getParentId() != null && !Objects.equals(newOrgName, existing.getOrgName()))
        {
            checkOrgNameUnique(companyId, existing.getParentId(), newOrgName, existing.getId());
        }
        existing.setOrgName(newOrgName);
        existing.setShortName(org.getShortName());
        existing.setAlias(org.getAlias());
        existing.setOrgCategory(org.getOrgCategory());
        if (org.getShowInOrg() != null)
        {
            existing.setShowInOrg(org.getShowInOrg());
        }
        if (org.getIsAccountingOrg() != null)
        {
            existing.setIsAccountingOrg(org.getIsAccountingOrg());
        }
        existing.setOwnerUserId(org.getOwnerUserId());
        existing.setDisplayLevel(org.getDisplayLevel());
        existing.setManagerEmployeeId(org.getManagerEmployeeId());
        existing.setSortOrder(org.getSortOrder());
        existing.setEffectiveStart(org.getEffectiveStart());
        existing.setEffectiveEnd(org.getEffectiveEnd());
        existing.setRemark(org.getRemark());
        applyUpdateAudit(existing, operatorId);
        orgMapper.updateById(existing);
        // spec §5.1 §220：普通建/改/移/启停成功后 version+1
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, existing.getId(), "UPDATE", beforeSnapshot, toJsonOrNull(existing), operatorId);
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(Long orgId, Long newParentId, Long expectedVersion, Long operatorId)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        checkExpectedVersion(lock, expectedVersion);
        HrOrg org = requireOrg(companyId, orgId);
        if (Objects.equals(lock.getRootOrgId(), orgId))
        {
            throw new ServiceException("根组织不允许移动");
        }
        if (Objects.equals(orgId, newParentId))
        {
            throw new ServiceException("不能移动到自身");
        }
        if (newParentId == null)
        {
            throw new ServiceException("目标父组织不能为空");
        }
        List<ClosureRow> subtree = closureMapper.selectSubtreeRows(companyId, orgId);
        if (OrgClosureSupport.isInSubtree(subtree, newParentId))
        {
            throw new ServiceException("不能移动到自身子树内");
        }
        HrOrg newParent = orgMapper.selectById(newParentId);
        if (newParent == null || !STATUS_ACTIVE.equals(newParent.getStatus())
                || (newParent.getCompanyId() != null && !companyId.equals(newParent.getCompanyId())))
        {
            throw new ServiceException("目标父组织不存在或已停用");
        }
        checkOrgNameUnique(companyId, newParentId, normalizeOrgName(org.getOrgName()), orgId);
        List<ClosureRow> newParentRows = closureMapper.selectAncestorRows(companyId, newParentId);
        List<ClosureRow> rebuiltRows = OrgClosureSupport.rebuildRowsForMove(newParentRows, subtree);
        if (rebuiltRows.isEmpty())
        {
            throw new ServiceException("闭包重建结果为空");
        }
        String beforeSnapshot = toJsonOrNull(org);
        closureMapper.deleteAncestorLinks(companyId, orgId);
        closureMapper.batchInsert(companyId, rebuiltRows);
        org.setParentId(newParentId);
        applyUpdateAudit(org, operatorId);
        orgMapper.updateById(org);
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, orgId, "MOVE", beforeSnapshot, toJsonOrNull(org), operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long orgId, String status, Long expectedVersion, Long operatorId)
    {
        if (!STATUS_ACTIVE.equals(status) && !STATUS_INACTIVE.equals(status))
        {
            throw new ServiceException("组织状态非法（仅支持 ACTIVE/INACTIVE）");
        }
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        checkExpectedVersion(lock, expectedVersion);
        HrOrg org = requireOrg(companyId, orgId);
        if (STATUS_INACTIVE.equals(status) && Objects.equals(lock.getRootOrgId(), orgId))
        {
            throw new ServiceException("根组织不允许停用");
        }
        if (Objects.equals(status, org.getStatus()))
        {
            // 状态未变化：无业务效果，不写审计、不递增版本（避免版本噪音）
            return;
        }
        String beforeSnapshot = toJsonOrNull(org);
        org.setStatus(status);
        applyUpdateAudit(org, operatorId);
        orgMapper.updateById(org);
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, orgId, "STATUS", beforeSnapshot, toJsonOrNull(org), operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long orgId, Long operatorId)
    {
        Long companyId = companyContext.getCompanyId();
        HrOrgStructureLock lock = lockMapper.lockByCompany(companyId);
        if (lock == null)
        {
            throw new ServiceException("组织结构尚未初始化，请先创建根组织");
        }
        if (Objects.equals(lock.getRootOrgId(), orgId))
        {
            throw new ServiceException("根组织不允许删除");
        }
        // 公司归属校验（跨公司 ID 不可删）
        HrOrg existing = requireOrg(companyId, orgId);
        if (orgMapper.selectCount(Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId).eq(HrOrg::getParentId, orgId)) > 0)
        {
            throw new ServiceException("存在子组织，禁止删除");
        }
        // Ruling I（T9 回补）：存在 ACTIVE 任职记录的组织禁止删除（@TableLogic 自动附加 del_flag='0'）
        if (assignmentMapper.selectCount(Wrappers.<HrEmployeeAssignment>lambdaQuery()
                .eq(HrEmployeeAssignment::getCompanyId, companyId)
                .eq(HrEmployeeAssignment::getOrgId, orgId)
                .eq(HrEmployeeAssignment::getAssignmentStatus, "ACTIVE")) > 0)
        {
            throw new ServiceException("存在在职任职记录，禁止删除");
        }
        OrgReferenceCounts refs = orgReferenceService.countReferences(orgId);
        if (refs != null && refs.total() > 0)
        {
            throw new ServiceException("存在关联引用，禁止删除：" + orgReferenceService.describeReferences(refs));
        }
        String beforeSnapshot = toJsonOrNull(existing);
        // 逻辑删除走实体重载：deleteById(entity) 的 UPDATE 会带上 update_by/update_time
        HrOrg del = new HrOrg();
        del.setId(orgId);
        del.setUpdateBy(requireOperator(operatorId));
        del.setGmtModified(new Date());
        orgMapper.deleteById(del);
        closureMapper.delete(Wrappers.<HrOrgClosure>lambdaQuery()
                .eq(HrOrgClosure::getCompanyId, companyId)
                .and(w -> w.eq(HrOrgClosure::getAncestorId, orgId).or()
                        .eq(HrOrgClosure::getDescendantId, orgId)));
        lockMapper.bumpVersion(companyId);
        insertChangeLog(companyId, orgId, "DELETE", beforeSnapshot, null, operatorId);
    }

    @Override
    public Long currentVersion()
    {
        Long companyId = companyContext.getCompanyId();
        lockMapper.insertIgnore(companyId);
        // 只读路径不加锁：普通 SELECT（无 FOR UPDATE），避免读接口阻塞结构变更
        HrOrgStructureLock lock = lockMapper.selectByCompany(companyId);
        return lock == null ? 1L : lock.getVersion();
    }

    /**
     * 加载本公司组织；ID 不存在或归属他司一律按「组织不存在」处理（不泄露存在性）。
     * 归属判空：历史/测试数据 companyId 为空时不阻断（闭包与结构锁查询本身按公司隔离）。
     */
    private HrOrg requireOrg(Long companyId, Long orgId)
    {
        HrOrg org = orgId == null ? null : orgMapper.selectById(orgId);
        if (org == null || (org.getCompanyId() != null && !companyId.equals(org.getCompanyId())))
        {
            throw new ServiceException("组织不存在");
        }
        return org;
    }

    /** structureVersion 乐观锁：前端未携带（null）时不校验，携带即必须等于当前版本。 */
    private void checkExpectedVersion(HrOrgStructureLock lock, Long expectedVersion)
    {
        if (lock == null)
        {
            // 结构行未初始化（从未建过根组织）：不允许任何结构变更
            throw new ServiceException("组织结构尚未初始化，请先创建根组织");
        }
        if (expectedVersion != null && !expectedVersion.equals(lock.getVersion()))
        {
            throw new ServiceException("组织结构已被他人修改（版本冲突），请刷新后重试");
        }
    }

    private static String normalizeOrgName(String raw)
    {
        String name = raw == null ? null : raw.trim();
        if (!StringUtils.hasText(name))
        {
            throw new ServiceException("组织名称不能为空");
        }
        return name;
    }

    /** D3：org_type 仅允许 8 个业务值（大写），旧 DEPT 归一 DEPARTMENT，其余非法值拒绝。 */
    private static String normalizeOrgType(String raw)
    {
        if (!StringUtils.hasText(raw))
        {
            throw new ServiceException("组织类型不能为空");
        }
        String type = raw.trim().toUpperCase(Locale.ROOT);
        if (ORG_TYPE_DEPT_ALIAS.equals(type))
        {
            type = ORG_TYPE_DEPARTMENT;
        }
        if (!ALLOWED_ORG_TYPES.contains(type))
        {
            throw new ServiceException("组织类型非法：" + raw);
        }
        return type;
    }

    /** D2：组织编码可选；提供时必须满足格式且公司内唯一（未删除记录内）。 */
    private void checkOrgCodeAvailable(Long companyId, String requestedOrgCode, Long excludeId)
    {
        if (requestedOrgCode == null)
        {
            return;
        }
        if (!ORG_CODE_PATTERN.matcher(requestedOrgCode).matches())
        {
            throw new ServiceException("组织编码格式不合法（仅支持字母、数字、下划线、中划线，长度1-64）");
        }
        LambdaQueryWrapper<HrOrg> wrapper = Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId)
                .eq(HrOrg::getOrgCode, requestedOrgCode);
        if (excludeId != null)
        {
            wrapper.ne(HrOrg::getId, excludeId);
        }
        Long count = orgMapper.selectCount(wrapper);
        if (count != null && count > 0)
        {
            throw new ServiceException("组织编码已存在：" + requestedOrgCode);
        }
    }

    /** D6：同公司、同父（非根）、未删除（含停用）组织名称去空白后不得重复。 */
    private void checkOrgNameUnique(Long companyId, Long parentId, String orgName, Long excludeId)
    {
        if (parentId == null || orgName == null)
        {
            return;
        }
        LambdaQueryWrapper<HrOrg> wrapper = Wrappers.<HrOrg>lambdaQuery()
                .eq(HrOrg::getCompanyId, companyId)
                .eq(HrOrg::getParentId, parentId)
                .eq(HrOrg::getOrgName, orgName);
        if (excludeId != null)
        {
            wrapper.ne(HrOrg::getId, excludeId);
        }
        Long count = orgMapper.selectCount(wrapper);
        if (count != null && count > 0)
        {
            throw new ServiceException("同一父组织下组织名称已存在：" + orgName);
        }
    }

    private static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Ruling K：org_code NOT NULL 且正式编码依赖 insert 后的雪花 ID，
     * insert 前先写占位码（TMP-<UUID32>）过约束；insert 成功后同事务改名为
     * org_type + "-" + id（失败整体回滚，不留残留行）。
     */
    private static String temporaryCode()
    {
        return "TMP-" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * insert 后落正式组织编码（同事务，与 insert 同成败）。
     *
     * <p>只在 create 路径内部调用，入参 org 已由 {@link #applyCreateAudit} 落好数字串操作人，
     * 这里的 updateById 沿用同一实体，不再覆写审计列。</p>
     */
    private void finalizeOrgCode(HrOrg org)
    {
        org.setOrgCode(org.getOrgType() + "-" + org.getId());
        orgMapper.updateById(org); // hrm-audit-ok hr_org 审计列沿用调用方 applyCreateAudit 的 operatorId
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

    /**
     * hr_* 表的 create_by/update_by 为 BIGINT（spec §5.10：由 getUserId() 写审计列），
     * 而 BaseEntity 的审计属性是 String —— 统一落数字串，让 MySQL 严格模式可隐式转 BIGINT，
     * 同时避免 BoryMetaObjectHandler 兜底填入账号名（'admin' 无法进 BIGINT 列）。
     */
    private void applyCreateAudit(HrOrg org, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        org.setCreateBy(operator);
        org.setUpdateBy(operator);
    }

    /** 更新路径只写 update_by（create_by 不动）。 */
    private void applyUpdateAudit(HrOrg org, Long operatorId)
    {
        org.setUpdateBy(requireOperator(operatorId));
        // updateById 传入的是 selectById 加载的实体，MetaObjectHandler 的 strictUpdateFill
        // 只补 null 字段、不会刷新旧值 —— 必须显式推进 update_time
        org.setGmtModified(new Date());
    }

    /** 追加组织变更审计（operate_time 由 DB DEFAULT CURRENT_TIMESTAMP 填充）。 */
    private void insertChangeLog(Long companyId, Long orgId, String changeType,
                                 String beforeSnapshot, String afterSnapshot, Long operatorId)
    {
        HrOrgChangeLog log = new HrOrgChangeLog();
        log.setCompanyId(companyId);
        log.setOrgId(orgId);
        log.setChangeType(changeType);
        log.setBeforeSnapshot(beforeSnapshot);
        log.setAfterSnapshot(afterSnapshot);
        log.setOperatorId(operatorId);
        changeLogMapper.insert(log);
    }

    /** 快照序列化：失败即业务异常（审计属事务的一部分，不能静默丢）。 */
    private String toJsonOrNull(Object value)
    {
        if (value == null)
        {
            return null;
        }
        try
        {
            return MAPPER.writeValueAsString(value);
        }
        catch (Exception e)
        {
            throw new ServiceException("组织变更快照序列化失败：" + e.getMessage());
        }
    }
}
