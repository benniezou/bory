package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectDeliverable;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmDeliverableDeliverDTO;
import com.bory.pm.domain.dto.PmDeliverableReviewDTO;
import com.bory.pm.domain.dto.PmDeliverableSaveDTO;
import com.bory.pm.mapper.PmProjectDeliverableMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmDeliverableService;

import java.util.List;
import com.bory.pm.service.IPmProjectService;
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
public class PmDeliverableServiceImpl implements IPmDeliverableService
{
    /** erp_pm_deliverable_type 字典值 */
    private static final Set<String> DELIVERABLE_TYPES =
            Set.of("DOCUMENT", "DRAWING", "SAMPLE", "REPORT", "SOFTWARE", "OTHER");
    /** erp_pm_deliverable_review_status 字典值 */
    private static final Set<String> REVIEW_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");
    /** 字典默认值（is_default=Y） */
    private static final String DEFAULT_TYPE = "DOCUMENT";
    private static final String DEFAULT_REVIEW_STATUS = "PENDING";
    /** 审核通过：字典 erp_pm_deliverable_review_status 的 APPROVED */
    private static final String REVIEW_APPROVED = "APPROVED";

    private final PmProjectDeliverableMapper deliverableMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;

    public PmDeliverableServiceImpl(PmProjectDeliverableMapper deliverableMapper,
                                    PmProjectPhaseMapper phaseMapper,
                                    IPmProjectService projectService,
                                    BusinessNumberService businessNumberService)
    {
        this.deliverableMapper = deliverableMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<PmProjectDeliverable> pageDeliverables(Page<PmProjectDeliverable> page,
                                                        PmProjectDeliverable query)
    {
        LambdaQueryWrapper<PmProjectDeliverable> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectDeliverable::getProjectId, query.getProjectId())
                    .eq(query.getPhaseId() != null, PmProjectDeliverable::getPhaseId, query.getPhaseId())
                    .eq(StringUtils.hasText(query.getDeliverableType()),
                            PmProjectDeliverable::getDeliverableType, query.getDeliverableType())
                    .eq(StringUtils.hasText(query.getReviewStatus()),
                            PmProjectDeliverable::getReviewStatus, query.getReviewStatus())
                    .eq(StringUtils.hasText(query.getDeliveryStatus()),
                            PmProjectDeliverable::getDeliveryStatus, query.getDeliveryStatus())
                    .like(StringUtils.hasText(query.getDeliverableCode()),
                            PmProjectDeliverable::getDeliverableCode, query.getDeliverableCode())
                    .like(StringUtils.hasText(query.getDeliverableName()),
                            PmProjectDeliverable::getDeliverableName, query.getDeliverableName());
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
                    wrapper.eq(PmProjectDeliverable::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectDeliverable::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectDeliverable::getDeliverableCode);
        return deliverableMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectDeliverable getDeliverable(Long id)
    {
        return requireDeliverable(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDeliverable(PmDeliverableSaveDTO dto)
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
        String reviewStatus = StringUtils.hasText(dto.getReviewStatus())
                ? dto.getReviewStatus() : DEFAULT_REVIEW_STATUS;
        requireDict(REVIEW_STATUSES, reviewStatus, "审核状态");
        // 交付状态只能经审核/交付动作推进，新增固定为 PLANNED
        String deliveryStatus = StringUtils.hasText(dto.getDeliveryStatus())
                ? dto.getDeliveryStatus() : PmConstants.DELIVERY_PLANNED;
        if (!PmConstants.DELIVERY_PLANNED.equals(deliveryStatus))
        {
            throw new ServiceException("新增交付物的交付状态只能为 PLANNED");
        }
        PmProjectDeliverable deliverable = new PmProjectDeliverable();
        deliverable.setProjectId(dto.getProjectId());
        deliverable.setPhaseId(dto.getPhaseId());
        deliverable.setDeliverableCode(businessNumberService.generate(PmConstants.NUMBER_DELIVERABLE, Map.of()));
        deliverable.setDeliverableName(dto.getDeliverableName());
        deliverable.setDeliverableType(type);
        deliverable.setFileId(dto.getFileId());
        deliverable.setVersionNo(dto.getVersionNo());
        deliverable.setOwnerUserId(dto.getOwnerUserId());
        deliverable.setReviewStatus(reviewStatus);
        deliverable.setDeliveryStatus(deliveryStatus);
        deliverable.setRemark(dto.getRemark());
        deliverableMapper.insert(deliverable);
        return deliverable.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDeliverable(PmDeliverableSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("交付物ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
        PmProjectDeliverable deliverable = requireDeliverable(dto.getId());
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
            PmProjectDeliverable deliverable = requireDeliverable(id);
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
    public boolean review(Long id, PmDeliverableReviewDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getReviewStatus()))
        {
            throw new ServiceException("审核状态不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "交付物");
        requireDict(REVIEW_STATUSES, dto.getReviewStatus(), "审核状态");
        PmProjectDeliverable deliverable = requireDeliverable(id);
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
    public boolean deliver(Long id, PmDeliverableDeliverDTO dto)
    {
        OptimisticLockUtils.requireVersion(dto == null ? null : dto.getVersion(), "交付物");
        PmProjectDeliverable deliverable = requireDeliverable(id);
        projectService.requireEditableProject(deliverable.getProjectId());
        if (isDeliveryFinal(deliverable.getDeliveryStatus()))
        {
            throw new ServiceException("交付物已交付或已验收，不能重复交付");
        }
        if (!REVIEW_APPROVED.equals(deliverable.getReviewStatus()))
        {
            throw new ServiceException("交付物审核未通过，不能交付：「" + deliverable.getDeliverableName() + "」");
        }
        deliverable.setDeliveryStatus(PmConstants.DELIVERY_DELIVERED);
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

    private PmProjectDeliverable requireDeliverable(Long id)
    {
        PmProjectDeliverable deliverable = deliverableMapper.selectById(id);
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
        PmProjectPhase phase = phaseMapper.selectById(phaseId);
        if (phase == null || !Objects.equals(phase.getProjectId(), projectId))
        {
            throw new ServiceException("阶段不存在或不属于该项目");
        }
    }

    /** 终态交付状态：DELIVERED / ACCEPTED（PmConstants.DELIVERY_VALID） */
    private boolean isDeliveryFinal(String deliveryStatus)
    {
        return deliveryStatus != null && PmConstants.DELIVERY_VALID.contains(deliveryStatus);
    }

    private void requireDict(Set<String> allowed, String value, String label)
    {
        if (!allowed.contains(value))
        {
            throw new ServiceException(label + "取值非法：" + value);
        }
    }
}
