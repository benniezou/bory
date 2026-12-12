package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectBomHistory;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectRdProfile;
import com.bory.pm.domain.dto.PmBomLinkDTO;
import com.bory.pm.domain.dto.PmRdProfileSaveDTO;
import com.bory.pm.domain.vo.PmRdDetailVO;
import com.bory.pm.mapper.PmProjectBomHistoryMapper;
import com.bory.pm.mapper.PmProjectBomLinkMapper;
import com.bory.pm.mapper.PmProjectRdProfileMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmRdService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 研发扩展档与项目BOM关联服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmRdServiceImpl implements IPmRdService
{
    /** 客户确认状态字典无专门定义，沿用 erp_pm_customer_feedback_status 的默认值 PENDING */
    private static final String DEFAULT_CUSTOMER_APPROVAL_STATUS = "PENDING";

    private final PmProjectRdProfileMapper rdProfileMapper;
    private final PmProjectBomLinkMapper bomLinkMapper;
    private final PmProjectBomHistoryMapper bomHistoryMapper;
    private final IPmProjectService projectService;

    public PmRdServiceImpl(PmProjectRdProfileMapper rdProfileMapper,
                           PmProjectBomLinkMapper bomLinkMapper,
                           PmProjectBomHistoryMapper bomHistoryMapper,
                           IPmProjectService projectService)
    {
        this.rdProfileMapper = rdProfileMapper;
        this.bomLinkMapper = bomLinkMapper;
        this.bomHistoryMapper = bomHistoryMapper;
        this.projectService = projectService;
    }

    @Override
    public IPage<PmProjectRdProfile> pageRdProfiles(Page<PmProjectRdProfile> page, PmProjectRdProfile query)
    {
        LambdaQueryWrapper<PmProjectRdProfile> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectRdProfile::getProjectId, query.getProjectId())
                    .like(StringUtils.hasText(query.getCustomerRequestNo()),
                            PmProjectRdProfile::getCustomerRequestNo, query.getCustomerRequestNo())
                    .like(StringUtils.hasText(query.getTargetProductModel()),
                            PmProjectRdProfile::getTargetProductModel, query.getTargetProductModel());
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
                    wrapper.eq(PmProjectRdProfile::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectRdProfile::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectRdProfile::getGmtCreate);
        return rdProfileMapper.selectPage(page, wrapper);
    }

    @Override
    public PmRdDetailVO getRdDetail(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        PmRdDetailVO vo = new PmRdDetailVO();
        vo.setProfile(getProfileByProject(projectId));
        vo.setBomLink(getActiveBomLink(projectId));
        vo.setBomHistories(listBomHistories(projectId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRdProfile(PmRdProfileSaveDTO dto)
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
        PmProjectRdProfile profile = new PmProjectRdProfile();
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
    public boolean updateRdProfile(PmRdProfileSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("研发扩展档ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "研发扩展档");
        PmProjectRdProfile profile = rdProfileMapper.selectById(dto.getId());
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
        PmProjectRdProfile profile = getProfileByProject(projectId);
        if (profile == null)
        {
            throw new ServiceException("研发扩展档不存在或已删除");
        }
        rdProfileMapper.deleteById(profile.getId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long linkBom(PmBomLinkDTO dto)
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
        Long operator = SecurityUtils.getUserId();
        LocalDateTime now = LocalDateTime.now();
        PmProjectBomLink existing = getActiveBomLink(dto.getProjectId());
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
                    dto.getBomVersionId(), dto.getChangeNo(), dto.getChangeReason(), operator, now);
            bomLinkMapper.deleteById(existing.getId());
        }
        PmProjectBomLink link = new PmProjectBomLink();
        link.setProjectId(dto.getProjectId());
        link.setBomId(dto.getBomId());
        link.setBomVersionId(dto.getBomVersionId());
        link.setRelationStatus(PmConstants.BOM_RELATION_ACTIVE);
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
        PmProjectBomLink existing = getActiveBomLink(projectId);
        if (existing == null)
        {
            throw new ServiceException("项目当前未关联BOM");
        }
        Long operator = SecurityUtils.getUserId();
        LocalDateTime now = LocalDateTime.now();
        // 取消关联无新版本，履历 to_bom_version_id 非空，记录为同一版本
        writeBomHistory(existing.getProjectId(), existing.getBomId(), existing.getBomVersionId(),
                existing.getBomVersionId(), null, "取消BOM关联", operator, now);
        bomLinkMapper.deleteById(existing.getId());
        return true;
    }

    @Override
    public List<PmProjectBomHistory> listBomHistories(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectBomHistory> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBomHistory::getProjectId, projectId)
                .orderByDesc(PmProjectBomHistory::getChangedAt);
        return bomHistoryMapper.selectList(wrapper);
    }

    @Override
    public PmProjectBomLink getActiveBomLink(Long projectId)
    {
        LambdaQueryWrapper<PmProjectBomLink> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectBomLink::getProjectId, projectId)
                .orderByDesc(PmProjectBomLink::getLinkedAt);
        List<PmProjectBomLink> links = bomLinkMapper.selectList(wrapper);
        return links.isEmpty() ? null : links.get(0);
    }

    /* ================= 内部方法 ================= */

    private PmProjectRdProfile getProfileByProject(Long projectId)
    {
        LambdaQueryWrapper<PmProjectRdProfile> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectRdProfile::getProjectId, projectId);
        List<PmProjectRdProfile> profiles = rdProfileMapper.selectList(wrapper);
        return profiles.isEmpty() ? null : profiles.get(0);
    }

    private void writeBomHistory(Long projectId, Long bomId, Long fromBomVersionId, Long toBomVersionId,
                                 String changeNo, String changeReason, Long operator, LocalDateTime changedAt)
    {
        PmProjectBomHistory history = new PmProjectBomHistory();
        history.setProjectId(projectId);
        history.setBomId(bomId);
        history.setFromBomVersionId(fromBomVersionId);
        history.setToBomVersionId(toBomVersionId);
        history.setChangeNo(changeNo);
        history.setChangeReason(changeReason);
        history.setChangedBy(operator);
        history.setChangedAt(changedAt);
        bomHistoryMapper.insert(history);
    }
}
