package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectBomHistory;
import com.bory.pm.domain.ProjectBomLink;
import com.bory.pm.domain.ProjectRdProfile;
import com.bory.pm.domain.dto.BomLinkDTO;
import com.bory.pm.domain.dto.RdProfileSaveDTO;
import com.bory.pm.domain.vo.RdDetailVO;
import com.bory.pm.mapper.ProjectBomHistoryMapper;
import com.bory.pm.mapper.ProjectBomLinkMapper;
import com.bory.pm.mapper.ProjectRdProfileMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.IRdService;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 研发扩展档与项目BOM关联服务实现
 * <p>
 * BOM 关联（Q118）：引用落库前校验 bory-plm 侧版本行存在且已发布、与主档同族，
 * 并快照 bomNo/bomVersion；历史悬空旧版本不阻断替换，履历快照相应置空。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class RdServiceImpl implements IRdService
{
    /** 客户确认状态字典无专门定义，沿用 erp_pm_customer_feedback_status 的默认值 PENDING */
    private static final String DEFAULT_CUSTOMER_APPROVAL_STATUS = "PENDING";

    /** bory-plm 字典 erp_bom_status：2 已发布。仅已发布版本允许被项目关联（Q118） */
    private static final String MD_BOM_STATUS_PUBLISHED = "2";

    private final ProjectRdProfileMapper rdProfileMapper;
    private final ProjectBomLinkMapper bomLinkMapper;
    private final ProjectBomHistoryMapper bomHistoryMapper;
    private final MaterialBomMapper materialBomMapper;
    private final IProjectService projectService;

    public RdServiceImpl(ProjectRdProfileMapper rdProfileMapper,
                           ProjectBomLinkMapper bomLinkMapper,
                           ProjectBomHistoryMapper bomHistoryMapper,
                           MaterialBomMapper materialBomMapper,
                           IProjectService projectService)
    {
        this.rdProfileMapper = rdProfileMapper;
        this.bomLinkMapper = bomLinkMapper;
        this.bomHistoryMapper = bomHistoryMapper;
        this.materialBomMapper = materialBomMapper;
        this.projectService = projectService;
    }

    @Override
    public IPage<ProjectRdProfile> pageRdProfiles(Page<ProjectRdProfile> page, ProjectRdProfile query)
    {
        LambdaQueryWrapper<ProjectRdProfile> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectRdProfile::getProjectId, query.getProjectId())
                    .like(StringUtils.hasText(query.getCustomerRequestNo()),
                            ProjectRdProfile::getCustomerRequestNo, query.getCustomerRequestNo())
                    .like(StringUtils.hasText(query.getTargetProductModel()),
                            ProjectRdProfile::getTargetProductModel, query.getTargetProductModel());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(ProjectRdProfile::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectRdProfile::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectRdProfile::getGmtCreate);
        return rdProfileMapper.selectPage(page, wrapper);
    }

    @Override
    public RdDetailVO getRdDetail(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        RdDetailVO vo = new RdDetailVO();
        vo.setProfile(getProfileByProject(projectId));
        vo.setBomLink(getActiveBomLink(projectId));
        vo.setBomHistories(listBomHistories(projectId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRdProfile(RdProfileSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        if (getProfileByProject(dto.getProjectId()) != null)
        {
            throw new ServiceException("该项目已存在研发扩展档，请直接编辑");
        }
        ProjectRdProfile profile = new ProjectRdProfile();
        profile.setProjectId(dto.getProjectId());
        profile.setCustomerRequestNo(dto.getCustomerRequestNo());
        profile.setCustomerProductModel(dto.getCustomerProductModel());
        profile.setTargetProductModel(dto.getTargetProductModel());
        profile.setTargetSampleQty(dto.getTargetSampleQty());
        profile.setTargetSampleDate(dto.getTargetSampleDate());
        profile.setTargetMassDate(dto.getTargetMassDate());
        profile.setTargetUnitPrice(dto.getTargetUnitPrice());
        profile.setTargetCurrency(dto.getTargetCurrency());
        profile.setProductSpecSummary(dto.getProductSpecSummary());
        profile.setTechnicalRequirement(dto.getTechnicalRequirement());
        profile.setTestRequirement(dto.getTestRequirement());
        profile.setCertificationRequirement(dto.getCertificationRequirement());
        profile.setRdLeaderUserId(dto.getRdLeaderUserId());
        profile.setCustomerApprovalStatus(StringUtils.hasText(dto.getCustomerApprovalStatus())
                ? dto.getCustomerApprovalStatus() : DEFAULT_CUSTOMER_APPROVAL_STATUS);
        profile.setRemark(dto.getRemark());
        rdProfileMapper.insert(profile);
        return profile.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRdProfile(RdProfileSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("研发扩展档ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "研发扩展档");
        ProjectRdProfile profile = rdProfileMapper.selectById(dto.getId());
        if (profile == null)
        {
            throw new ServiceException("研发扩展档不存在或已删除");
        }
        projectService.requireEditableProject(profile.getProjectId());
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), profile.getProjectId()))
        {
            throw new ServiceException("研发扩展档不允许跨项目移动");
        }
        if (dto.getCustomerRequestNo() != null)
        {
            profile.setCustomerRequestNo(dto.getCustomerRequestNo());
        }
        if (dto.getCustomerProductModel() != null)
        {
            profile.setCustomerProductModel(dto.getCustomerProductModel());
        }
        if (dto.getTargetProductModel() != null)
        {
            profile.setTargetProductModel(dto.getTargetProductModel());
        }
        if (dto.getTargetSampleQty() != null)
        {
            profile.setTargetSampleQty(dto.getTargetSampleQty());
        }
        if (dto.getTargetSampleDate() != null)
        {
            profile.setTargetSampleDate(dto.getTargetSampleDate());
        }
        if (dto.getTargetMassDate() != null)
        {
            profile.setTargetMassDate(dto.getTargetMassDate());
        }
        if (dto.getTargetUnitPrice() != null)
        {
            profile.setTargetUnitPrice(dto.getTargetUnitPrice());
        }
        if (dto.getTargetCurrency() != null)
        {
            profile.setTargetCurrency(dto.getTargetCurrency());
        }
        if (dto.getProductSpecSummary() != null)
        {
            profile.setProductSpecSummary(dto.getProductSpecSummary());
        }
        if (dto.getTechnicalRequirement() != null)
        {
            profile.setTechnicalRequirement(dto.getTechnicalRequirement());
        }
        if (dto.getTestRequirement() != null)
        {
            profile.setTestRequirement(dto.getTestRequirement());
        }
        if (dto.getCertificationRequirement() != null)
        {
            profile.setCertificationRequirement(dto.getCertificationRequirement());
        }
        if (dto.getRdLeaderUserId() != null)
        {
            profile.setRdLeaderUserId(dto.getRdLeaderUserId());
        }
        if (StringUtils.hasText(dto.getCustomerApprovalStatus()))
        {
            profile.setCustomerApprovalStatus(dto.getCustomerApprovalStatus());
        }
        if (dto.getRemark() != null)
        {
            profile.setRemark(dto.getRemark());
        }
        profile.setVersion(dto.getVersion());
        int rows = rdProfileMapper.updateById(profile);
        OptimisticLockUtils.checkUpdated(rows, "研发扩展档");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRdProfile(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(projectId);
        ProjectRdProfile profile = getProfileByProject(projectId);
        if (profile == null)
        {
            throw new ServiceException("研发扩展档不存在或已删除");
        }
        rdProfileMapper.deleteById(profile.getId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long linkBom(BomLinkDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (dto.getBomId() == null || dto.getBomId() <= 0)
        {
            throw new ServiceException("BOM主档ID必须为正整数");
        }
        if (dto.getBomVersionId() == null || dto.getBomVersionId() <= 0)
        {
            throw new ServiceException("BOM版本ID必须为正整数");
        }
        projectService.requireEditableProject(dto.getProjectId());
        // Q118：跨模块引用守卫——版本行必须存在且已发布，且与主档同族（成品物料+BOM类型一致）
        MaterialBom versionBom = requirePublishedBomVersion(dto.getBomVersionId());
        if (!Objects.equals(dto.getBomId(), dto.getBomVersionId()))
        {
            MaterialBom masterBom = materialBomMapper.selectById(dto.getBomId());
            if (masterBom == null)
            {
                throw new ServiceException("BOM主档不存在或已删除：" + dto.getBomId());
            }
            if (!Objects.equals(masterBom.getParentMaterialId(), versionBom.getParentMaterialId())
                    || !Objects.equals(masterBom.getBomType(), versionBom.getBomType()))
            {
                throw new ServiceException("BOM版本与BOM主档不属于同一BOM（成品物料与BOM类型须一致）");
            }
        }
        Long operator = SecurityUtils.getUserId();
        LocalDateTime now = LocalDateTime.now();
        ProjectBomLink existing = getActiveBomLink(dto.getProjectId());
        if (existing != null)
        {
            if (Objects.equals(existing.getBomId(), dto.getBomId())
                    && Objects.equals(existing.getBomVersionId(), dto.getBomVersionId()))
            {
                throw new ServiceException("项目已关联该BOM版本，无需重复关联");
            }
            if (!StringUtils.hasText(dto.getChangeReason()))
            {
                throw new ServiceException("替换BOM版本必须填写变更原因");
            }
            // 同一事务内：软删旧生效关联 → 写履历 → 插入新生效关联
            writeBomHistory(existing.getProjectId(), existing.getBomId(), existing.getBomVersionId(),
                    dto.getBomVersionId(), versionBom, bomVersionLabelOf(existing.getBomVersionId()),
                    dto.getChangeNo(), dto.getChangeReason(), operator, now);
            bomLinkMapper.deleteById(existing.getId());
        }
        ProjectBomLink link = new ProjectBomLink();
        link.setProjectId(dto.getProjectId());
        link.setBomId(dto.getBomId());
        link.setBomVersionId(dto.getBomVersionId());
        link.setBomNo(versionBom.getBomNo());
        link.setBomVersion(versionBom.getBomVersion());
        link.setRelationStatus(ProjectConstants.BOM_RELATION_ACTIVE);
        link.setLinkedAt(now);
        link.setLinkedBy(operator);
        link.setRemark(dto.getRemark());
        bomLinkMapper.insert(link);
        return link.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlinkBom(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(projectId);
        ProjectBomLink existing = getActiveBomLink(projectId);
        if (existing == null)
        {
            throw new ServiceException("项目当前未关联BOM");
        }
        Long operator = SecurityUtils.getUserId();
        LocalDateTime now = LocalDateTime.now();
        // 取消关联无新版本，履历 to_bom_version_id 非空，记录为同一版本；源版本若已删仅快照为空的 ID
        MaterialBom current = materialBomMapper.selectById(existing.getBomVersionId());
        writeBomHistory(existing.getProjectId(), existing.getBomId(), existing.getBomVersionId(),
                existing.getBomVersionId(), current, current == null ? null : current.getBomVersion(),
                null, "取消BOM关联", operator, now);
        bomLinkMapper.deleteById(existing.getId());
        return true;
    }

    @Override
    public List<ProjectBomHistory> listBomHistories(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectBomHistory> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectBomHistory::getProjectId, projectId)
                .orderByDesc(ProjectBomHistory::getChangedAt);
        return bomHistoryMapper.selectList(wrapper);
    }

    @Override
    public ProjectBomLink getActiveBomLink(Long projectId)
    {
        LambdaQueryWrapper<ProjectBomLink> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectBomLink::getProjectId, projectId)
                .orderByDesc(ProjectBomLink::getLinkedAt);
        List<ProjectBomLink> links = bomLinkMapper.selectList(wrapper);
        return links.isEmpty() ? null : links.get(0);
    }

    /* ================= 内部方法 ================= */

    private ProjectRdProfile getProfileByProject(Long projectId)
    {
        LambdaQueryWrapper<ProjectRdProfile> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectRdProfile::getProjectId, projectId);
        List<ProjectRdProfile> profiles = rdProfileMapper.selectList(wrapper);
        return profiles.isEmpty() ? null : profiles.get(0);
    }

    /** 校验 bory-plm 侧 BOM 版本行存在且已发布（Q118 跨模块引用守卫） */
    private MaterialBom requirePublishedBomVersion(Long bomVersionId)
    {
        MaterialBom versionBom = materialBomMapper.selectById(bomVersionId);
        if (versionBom == null)
        {
            throw new ServiceException("BOM版本不存在或已删除：" + bomVersionId);
        }
        if (!MD_BOM_STATUS_PUBLISHED.equals(versionBom.getBomStatus()))
        {
            throw new ServiceException("BOM版本「" + versionBom.getBomNo() + " " + versionBom.getBomVersion()
                    + "」未处于已发布状态，不能关联项目");
        }
        return versionBom;
    }

    /** 历史版本行号快照：源版本已被删除（悬空引用）时返回 null，不阻断履历写入 */
    private String bomVersionLabelOf(Long bomVersionId)
    {
        MaterialBom bom = bomVersionId == null ? null : materialBomMapper.selectById(bomVersionId);
        return bom == null ? null : bom.getBomVersion();
    }

    private void writeBomHistory(Long projectId, Long bomId, Long fromBomVersionId, Long toBomVersionId,
                                 MaterialBom toBom, String fromBomVersion,
                                 String changeNo, String changeReason, Long operator, LocalDateTime changedAt)
    {
        ProjectBomHistory history = new ProjectBomHistory();
        history.setProjectId(projectId);
        history.setBomId(bomId);
        history.setFromBomVersionId(fromBomVersionId);
        history.setToBomVersionId(toBomVersionId);
        history.setBomNo(toBom == null ? null : toBom.getBomNo());
        history.setFromBomVersion(fromBomVersion);
        history.setToBomVersion(toBom == null ? null : toBom.getBomVersion());
        history.setChangeNo(changeNo);
        history.setChangeReason(changeReason);
        history.setChangedBy(operator);
        history.setChangedAt(changedAt);
        history.setTraceId(MDC.get(TraceIdFilter.TRACE_ID_KEY));
        bomHistoryMapper.insert(history);
    }
}
