package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.dto.DeliverableDeliverDTO;
import com.bory.pm.domain.dto.DeliverableReviewDTO;
import com.bory.pm.domain.dto.DeliverableSaveDTO;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.service.IDeliverableService;

import java.util.List;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目交付物服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class DeliverableServiceImpl implements IDeliverableService
{
    /** erp_pm_deliverable_type 字典值（A03 十类，pm-spec §9 C7；既有六类 DOCUMENT/DRAWING/
     *  SAMPLE/REPORT/SOFTWARE/OTHER 保留为九类归并兜底值，本批补 DESIGN/BOM/SOP/TRANSFER） */
    private static final Set<String> DELIVERABLE_TYPES =
            Set.of("DOCUMENT", "DRAWING", "SAMPLE", "REPORT", "SOFTWARE", "OTHER",
                    "DESIGN", "BOM", "SOP", "TRANSFER");
    /** erp_pm_deliverable_source_type 字典值（AUDIT-002 §5.1 权威归属二分） */
    private static final Set<String> SOURCE_TYPES =
            Set.of(ProjectConstants.SOURCE_NATIVE, ProjectConstants.SOURCE_REFERENCE);
    /** erp_pm_deliverable_review_status 字典值 */
    private static final Set<String> REVIEW_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");
    /** 字典默认值（is_default=Y） */
    private static final String DEFAULT_TYPE = "DOCUMENT";
    private static final String DEFAULT_REVIEW_STATUS = "PENDING";
    /** 审核通过：字典 erp_pm_deliverable_review_status 的 APPROVED */
    private static final String REVIEW_APPROVED = "APPROVED";

    private final ProjectDeliverableMapper deliverableMapper;
    private final ProjectPhaseMapper phaseMapper;
    private final IProjectService projectService;
    private final BusinessNumberService businessNumberService;

    public DeliverableServiceImpl(ProjectDeliverableMapper deliverableMapper,
                                    ProjectPhaseMapper phaseMapper,
                                    IProjectService projectService,
                                    BusinessNumberService businessNumberService)
    {
        this.deliverableMapper = deliverableMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<ProjectDeliverable> pageDeliverables(Page<ProjectDeliverable> page,
                                                        ProjectDeliverable query)
    {
        LambdaQueryWrapper<ProjectDeliverable> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectDeliverable::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, ProjectDeliverable::getPhaseId, query.getPhaseId())
                    .eq(StringUtils.hasText(query.getDeliverableType()),
                            ProjectDeliverable::getDeliverableType, query.getDeliverableType())
                    .eq(StringUtils.hasText(query.getReviewStatus()),
                            ProjectDeliverable::getReviewStatus, query.getReviewStatus())
                    .eq(StringUtils.hasText(query.getDeliveryStatus()),
                            ProjectDeliverable::getDeliveryStatus, query.getDeliveryStatus())
                    .like(StringUtils.hasText(query.getDeliverableCode()),
                            ProjectDeliverable::getDeliverableCode, query.getDeliverableCode())
                    .like(StringUtils.hasText(query.getDeliverableName()),
                            ProjectDeliverable::getDeliverableName, query.getDeliverableName());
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
                    wrapper.eq(ProjectDeliverable::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectDeliverable::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(ProjectDeliverable::getDeliverableCode);
        return deliverableMapper.selectPage(page, wrapper);
    }

    @Override
    public ProjectDeliverable getDeliverable(Long id)
    {
        return requireDeliverable(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDeliverable(DeliverableSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (!StringUtils.hasText(dto.getDeliverableName()))
        {
            throw new ServiceException("交付物名称不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        validatePhase(dto.getProjectId(), dto.getPhaseId());
        String type = StringUtils.hasText(dto.getDeliverableType()) ? dto.getDeliverableType() : DEFAULT_TYPE;
        requireDict(DELIVERABLE_TYPES, type, "交付物类型");
        // 审核状态只能经审核动作推进，新增固定为 PENDING（与交付状态同口径）
        String reviewStatus = DEFAULT_REVIEW_STATUS;
        requireDict(REVIEW_STATUSES, reviewStatus, "审核状态");
        // 交付状态只能经审核/交付动作推进，新增固定为 PLANNED
        String deliveryStatus = StringUtils.hasText(dto.getDeliveryStatus())
                ? dto.getDeliveryStatus() : ProjectConstants.DELIVERY_PLANNED;
        if (!ProjectConstants.DELIVERY_PLANNED.equals(deliveryStatus))
        {
            throw new ServiceException("新增交付物的交付状态只能为 PLANNED");
        }
        String sourceType = StringUtils.hasText(dto.getSourceType())
                ? dto.getSourceType() : ProjectConstants.SOURCE_NATIVE;
        requireDict(SOURCE_TYPES, sourceType, "成果权威归属");
        validateAuthoritySplit(sourceType, dto.getFileId(), dto.getAuthorityModule(),
                dto.getAuthorityObjectId(), dto.getAuthorityVersion());
        ProjectDeliverable deliverable = new ProjectDeliverable();
        deliverable.setProjectId(dto.getProjectId());
        deliverable.setPhaseId(dto.getPhaseId());
        deliverable.setDeliverableCode(businessNumberService.generate(ProjectConstants.NUMBER_DELIVERABLE, Map.of()));
        deliverable.setDeliverableName(dto.getDeliverableName());
        deliverable.setDeliverableType(type);
        deliverable.setSourceType(sourceType);
        deliverable.setAuthorityModule(dto.getAuthorityModule());
        deliverable.setAuthorityObjectId(dto.getAuthorityObjectId());
        deliverable.setAuthorityVersion(dto.getAuthorityVersion());
        deliverable.setFileId(dto.getFileId());
        deliverable.setVersionNo(dto.getVersionNo());
        deliverable.setOwnerUserId(dto.getOwnerUserId());
        deliverable.setOwnerDeptId(dto.getOwnerDeptId());
        deliverable.setRequiredFlag(dto.getRequiredFlag() == null ? 1 : dto.getRequiredFlag());
        deliverable.setAcceptRequired(dto.getAcceptRequired() == null ? 1 : dto.getAcceptRequired());
        deliverable.setProductId(dto.getProductId());
        deliverable.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        deliverable.setSopVersionId(dto.getSopVersionId());
        deliverable.setReviewStatus(reviewStatus);
        deliverable.setDeliveryStatus(deliveryStatus);
        deliverable.setRemark(dto.getRemark());
        deliverableMapper.insert(deliverable);
        return deliverable.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDeliverable(DeliverableSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("交付物ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
        ProjectDeliverable deliverable = requireDeliverable(dto.getId());
        projectService.requireEditableProject(deliverable.getProjectId());
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), deliverable.getProjectId()))
        {
            throw new ServiceException("交付物不允许跨项目移动");
        }
        if (dto.getPhaseId() != null)
        {
            validatePhase(deliverable.getProjectId(), dto.getPhaseId());
            deliverable.setPhaseId(dto.getPhaseId());
        }
        if (StringUtils.hasText(dto.getDeliverableName()))
        {
            deliverable.setDeliverableName(dto.getDeliverableName());
        }
        if (StringUtils.hasText(dto.getDeliverableType()))
        {
            requireDict(DELIVERABLE_TYPES, dto.getDeliverableType(), "交付物类型");
            deliverable.setDeliverableType(dto.getDeliverableType());
        }
        if (dto.getFileId() != null)
        {
            deliverable.setFileId(dto.getFileId());
        }
        if (dto.getVersionNo() != null)
        {
            deliverable.setVersionNo(dto.getVersionNo());
        }
        if (dto.getOwnerUserId() != null)
        {
            deliverable.setOwnerUserId(dto.getOwnerUserId());
        }
        if (StringUtils.hasText(dto.getSourceType()))
        {
            requireDict(SOURCE_TYPES, dto.getSourceType(), "成果权威归属");
            deliverable.setSourceType(dto.getSourceType());
        }
        if (dto.getAuthorityModule() != null)
        {
            deliverable.setAuthorityModule(trimToNull(dto.getAuthorityModule()));
        }
        if (dto.getAuthorityObjectId() != null)
        {
            deliverable.setAuthorityObjectId(trimToNull(dto.getAuthorityObjectId()));
        }
        if (dto.getAuthorityVersion() != null)
        {
            deliverable.setAuthorityVersion(trimToNull(dto.getAuthorityVersion()));
        }
        if (dto.getOwnerDeptId() != null)
        {
            deliverable.setOwnerDeptId(dto.getOwnerDeptId());
        }
        if (dto.getRequiredFlag() != null)
        {
            deliverable.setRequiredFlag(dto.getRequiredFlag());
        }
        if (dto.getAcceptRequired() != null)
        {
            deliverable.setAcceptRequired(dto.getAcceptRequired());
        }
        if (dto.getProductId() != null)
        {
            deliverable.setProductId(dto.getProductId());
        }
        if (dto.getSortNo() != null)
        {
            deliverable.setSortNo(dto.getSortNo());
        }
        if (dto.getSopVersionId() != null)
        {
            deliverable.setSopVersionId(dto.getSopVersionId());
        }
        // 权威归属二分按合并后的最终值复验（校验②③，主档层）
        validateAuthoritySplit(
                StringUtils.hasText(deliverable.getSourceType())
                        ? deliverable.getSourceType() : ProjectConstants.SOURCE_NATIVE,
                deliverable.getFileId(), deliverable.getAuthorityModule(),
                deliverable.getAuthorityObjectId(), deliverable.getAuthorityVersion());
        if (dto.getRemark() != null)
        {
            deliverable.setRemark(dto.getRemark());
        }
        deliverable.setVersion(dto.getVersion());
        int rows = deliverableMapper.updateById(deliverable);
        OptimisticLockUtils.checkUpdated(rows, "交付物");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDeliverables(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的交付物");
        }
        for (Long id : ids)
        {
            ProjectDeliverable deliverable = requireDeliverable(id);
            projectService.requireEditableProject(deliverable.getProjectId());
            if (isDeliveryFinal(deliverable.getDeliveryStatus()))
            {
                throw new ServiceException("已交付或已验收的交付物不允许删除：「"
                        + deliverable.getDeliverableName() + "」");
            }
        }
        for (Long id : ids)
        {
            deliverableMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean review(Long id, DeliverableReviewDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getReviewStatus()))
        {
            throw new ServiceException("审核状态不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
        requireDict(REVIEW_STATUSES, dto.getReviewStatus(), "审核状态");
        ProjectDeliverable deliverable = requireDeliverable(id);
        projectService.requireEditableProject(deliverable.getProjectId());
        deliverable.setReviewStatus(dto.getReviewStatus());
        if (dto.getRemark() != null)
        {
            deliverable.setRemark(dto.getRemark());
        }
        deliverable.setVersion(dto.getVersion());
        int rows = deliverableMapper.updateById(deliverable);
        OptimisticLockUtils.checkUpdated(rows, "交付物");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deliver(Long id, DeliverableDeliverDTO dto)
    {
        OptimisticLockUtils.requireVersion(dto == null ? null : dto.getVersion(), "交付物");
        ProjectDeliverable deliverable = requireDeliverable(id);
        projectService.requireEditableProject(deliverable.getProjectId());
        if (isDeliveryFinal(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("交付物已交付或已验收，不能重复交付");
        }
        if (!REVIEW_APPROVED.equals(deliverable.getReviewStatus()))
        {
            throw new ServiceException("交付物审核未通过，不能交付：「" + deliverable.getDeliverableName() + "」");
        }
        deliverable.setDeliveryStatus(ProjectConstants.DELIVERY_DELIVERED);
        deliverable.setDeliveredAt(LocalDateTime.now());
        if (dto.getRemark() != null)
        {
            deliverable.setRemark(dto.getRemark());
        }
        deliverable.setVersion(dto.getVersion());
        int rows = deliverableMapper.updateById(deliverable);
        OptimisticLockUtils.checkUpdated(rows, "交付物");
        return true;
    }

    /* ================= 内部方法 ================= */

    private ProjectDeliverable requireDeliverable(Long id)
    {
        ProjectDeliverable deliverable = deliverableMapper.selectById(id);
        if (deliverable == null)
        {
            throw new ServiceException("交付物不存在或已删除");
        }
        return deliverable;
    }

    private void validatePhase(Long projectId, Long phaseId)
    {
        if (phaseId == null)
        {
            return;
        }
        ProjectPhase phase = phaseMapper.selectById(phaseId);
        if (phase == null || !Objects.equals(phase.getProjectId(), projectId))
        {
            throw new ServiceException("阶段不存在或不属于该项目");
        }
    }

    /** 终态交付状态：DELIVERED / ACCEPTED（ProjectConstants.DELIVERY_VALID） */
    private boolean isDeliveryFinal(String deliveryStatus)
    {
        return deliveryStatus != null && ProjectConstants.DELIVERY_VALID.contains(deliveryStatus);
    }

    private static String trimToNull(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * NATIVE/REFERENCE 主档层二分校验（AUDIT-002 §十校验②③）：
     * REFERENCE 必须 authority 三项齐且禁存 file_id（引用权威对象本身，非附件副本）；
     * NATIVE 禁止携带 authority 三项。file_id 本身对 NATIVE 主档可空（正式载体在版本行）。
     */
    private void validateAuthoritySplit(String sourceType, Long fileId, String authorityModule,
                                          String authorityObjectId, String authorityVersion)
    {
        if (ProjectConstants.SOURCE_REFERENCE.equals(sourceType))
        {
            boolean allAuthority = StringUtils.hasText(authorityModule)
                    && StringUtils.hasText(authorityObjectId)
                    && StringUtils.hasText(authorityVersion);
            if (!allAuthority)
            {
                throw new ServiceException("REFERENCE 交付物必须提供权威模块/权威对象ID/权威版本号三项");
            }
            if (fileId != null)
            {
                throw new ServiceException("REFERENCE 交付物禁止存 file_id（引用权威对象本身，非附件副本）");
            }
        }
        else if (ProjectConstants.SOURCE_NATIVE.equals(sourceType))
        {
            if (StringUtils.hasText(authorityModule) || StringUtils.hasText(authorityObjectId)
                    || StringUtils.hasText(authorityVersion))
            {
                throw new ServiceException("NATIVE 交付物禁止填写 authority 权威引用字段");
            }
        }
    }

    private void requireDict(Set<String> allowed, String value, String label)
    {
        if (!allowed.contains(value))
        {
            throw new ServiceException(label + "取值非法：" + value);
        }
    }
}
