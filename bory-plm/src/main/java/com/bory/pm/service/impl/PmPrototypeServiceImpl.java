package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectBomLink;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.PmProjectQaLink;
import com.bory.pm.domain.dto.PmPrototypeSaveDTO;
import com.bory.pm.domain.dto.PmPrototypeTestStatusDTO;
import com.bory.pm.mapper.PmProjectPrototypeMapper;
import com.bory.pm.mapper.PmProjectQaLinkMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmPrototypeService;
import com.bory.pm.service.IPmRdService;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目样品试制服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmPrototypeServiceImpl implements IPmPrototypeService
{
    /** erp_pm_prototype_test_status 字典值 */
    private static final Set<String> TEST_STATUSES = Set.of("PENDING", "TESTING", "PASSED", "FAILED");
    /** erp_pm_customer_feedback_status 字典值 */
    private static final Set<String> FEEDBACK_STATUSES =
            Set.of("PENDING", "RECEIVED", "APPROVED", "REJECTED");
    /** 字典默认值（is_default=Y） */
    private static final String DEFAULT_TEST_STATUS = "PENDING";
    private static final String DEFAULT_FEEDBACK_STATUS = "PENDING";

    private final PmProjectPrototypeMapper prototypeMapper;
    private final PmProjectQaLinkMapper qaLinkMapper;
    private final IPmProjectService projectService;
    private final IPmRdService rdService;
    private final BusinessNumberService businessNumberService;

    public PmPrototypeServiceImpl(PmProjectPrototypeMapper prototypeMapper,
                                  PmProjectQaLinkMapper qaLinkMapper,
                                  IPmProjectService projectService,
                                  IPmRdService rdService,
                                  BusinessNumberService businessNumberService)
    {
        this.prototypeMapper = prototypeMapper;
        this.qaLinkMapper = qaLinkMapper;
        this.projectService = projectService;
        this.rdService = rdService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<PmProjectPrototype> pagePrototypes(Page<PmProjectPrototype> page, PmProjectPrototype query)
    {
        LambdaQueryWrapper<PmProjectPrototype> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectPrototype::getProjectId, query.getProjectId())
                    .eq(StringUtils.hasText(query.getTestStatus()),
                            PmProjectPrototype::getTestStatus, query.getTestStatus())
                    .eq(StringUtils.hasText(query.getCustomerFeedbackStatus()),
                            PmProjectPrototype::getCustomerFeedbackStatus, query.getCustomerFeedbackStatus())
                    .like(StringUtils.hasText(query.getPrototypeNo()),
                            PmProjectPrototype::getPrototypeNo, query.getPrototypeNo());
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
                    wrapper.eq(PmProjectPrototype::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectPrototype::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectPrototype::getPrototypeRound);
        return prototypeMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectPrototype getPrototype(Long id)
    {
        return requirePrototype(id);
    }

    @Override
    public List<PmProjectPrototype> listProjectPrototypes(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectPrototype> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectPrototype::getProjectId, projectId)
                .orderByAsc(PmProjectPrototype::getPrototypeRound);
        return prototypeMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPrototype(PmPrototypeSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (dto.getPlannedQty() == null || dto.getPlannedQty().signum() <= 0)
        {
            throw new ServiceException("计划样品数量必须大于 0");
        }
        projectService.requireEditableProject(dto.getProjectId());
        if (StringUtils.hasText(dto.getCustomerFeedbackStatus()))
        {
            requireDict(FEEDBACK_STATUSES, dto.getCustomerFeedbackStatus(), "客户反馈状态");
        }
        Long bomId = dto.getBomId();
        Long bomVersionId = dto.getBomVersionId();
        if (bomId == null || bomVersionId == null)
        {
            PmProjectBomLink activeLink = rdService.getActiveBomLink(dto.getProjectId());
            if (activeLink == null)
            {
                throw new ServiceException("项目尚未建立生效BOM关联，请先在研发页关联BOM");
            }
            if (bomId == null)
            {
                bomId = activeLink.getBomId();
            }
            if (bomVersionId == null)
            {
                bomVersionId = activeLink.getBomVersionId();
            }
        }
        PmProjectPrototype prototype = new PmProjectPrototype();
        prototype.setProjectId(dto.getProjectId());
        prototype.setPrototypeNo(businessNumberService.generate(PmConstants.NUMBER_PROTOTYPE, Map.of()));
        prototype.setPrototypeRound(nextRound(dto.getProjectId()));
        prototype.setBomId(bomId);
        prototype.setBomVersionId(bomVersionId);
        prototype.setPlannedQty(dto.getPlannedQty());
        prototype.setActualQty(dto.getActualQty());
        prototype.setPlannedDate(dto.getPlannedDate());
        prototype.setActualDate(dto.getActualDate());
        prototype.setTestStatus(DEFAULT_TEST_STATUS);
        prototype.setCustomerFeedbackStatus(StringUtils.hasText(dto.getCustomerFeedbackStatus())
                ? dto.getCustomerFeedbackStatus() : DEFAULT_FEEDBACK_STATUS);
        prototype.setResultSummary(dto.getResultSummary());
        prototype.setRemark(dto.getRemark());
        prototypeMapper.insert(prototype);
        return prototype.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePrototype(PmPrototypeSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("试制记录ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "试制记录");
        PmProjectPrototype prototype = requirePrototype(dto.getId());
        projectService.requireEditableProject(prototype.getProjectId());
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), prototype.getProjectId()))
        {
            throw new ServiceException("试制记录不允许跨项目移动");
        }
        if (dto.getBomVersionId() != null)
        {
            if (dto.getBomVersionId() <= 0)
            {
                throw new ServiceException("BOM版本ID必须为正整数");
            }
            prototype.setBomVersionId(dto.getBomVersionId());
        }
        if (dto.getPlannedQty() != null)
        {
            if (dto.getPlannedQty().signum() <= 0)
            {
                throw new ServiceException("计划样品数量必须大于 0");
            }
            prototype.setPlannedQty(dto.getPlannedQty());
        }
        if (dto.getActualQty() != null)
        {
            if (dto.getActualQty().signum() < 0)
            {
                throw new ServiceException("实际完成数量不能为负数");
            }
            prototype.setActualQty(dto.getActualQty());
        }
        if (dto.getPlannedDate() != null)
        {
            prototype.setPlannedDate(dto.getPlannedDate());
        }
        if (dto.getActualDate() != null)
        {
            prototype.setActualDate(dto.getActualDate());
        }
        if (StringUtils.hasText(dto.getCustomerFeedbackStatus()))
        {
            requireDict(FEEDBACK_STATUSES, dto.getCustomerFeedbackStatus(), "客户反馈状态");
            prototype.setCustomerFeedbackStatus(dto.getCustomerFeedbackStatus());
        }
        if (dto.getResultSummary() != null)
        {
            prototype.setResultSummary(dto.getResultSummary());
        }
        if (dto.getRemark() != null)
        {
            prototype.setRemark(dto.getRemark());
        }
        prototype.setVersion(dto.getVersion());
        int rows = prototypeMapper.updateById(prototype);
        OptimisticLockUtils.checkUpdated(rows, "试制记录");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePrototypes(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的试制记录");
        }
        for (Long id : ids)
        {
            PmProjectPrototype prototype = requirePrototype(id);
            projectService.requireEditableProject(prototype.getProjectId());
        }
        for (Long id : ids)
        {
            // 级联软删该试制的品质检验批次关联，避免孤儿行
            LambdaQueryWrapper<PmProjectQaLink> qaWrapper = Wrappers.lambdaQuery();
            qaWrapper.eq(PmProjectQaLink::getPrototypeId, id);
            qaLinkMapper.delete(qaWrapper);
            prototypeMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTestStatus(Long id, PmPrototypeTestStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getTestStatus()))
        {
            throw new ServiceException("测试状态不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "试制记录");
        requireDict(TEST_STATUSES, dto.getTestStatus(), "测试状态");
        PmProjectPrototype prototype = requirePrototype(id);
        projectService.requireEditableProject(prototype.getProjectId());
        prototype.setTestStatus(dto.getTestStatus());
        if (dto.getRemark() != null)
        {
            prototype.setRemark(dto.getRemark());
        }
        prototype.setVersion(dto.getVersion());
        int rows = prototypeMapper.updateById(prototype);
        OptimisticLockUtils.checkUpdated(rows, "试制记录");
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectPrototype requirePrototype(Long id)
    {
        PmProjectPrototype prototype = prototypeMapper.selectById(id);
        if (prototype == null)
        {
            throw new ServiceException("试制记录不存在或已删除");
        }
        return prototype;
    }

    /**
     * 下一轮次 = 项目已有最大轮次 + 1（首次为 1）。
     */
    private Integer nextRound(Long projectId)
    {
        LambdaQueryWrapper<PmProjectPrototype> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectPrototype::getProjectId, projectId)
                .orderByDesc(PmProjectPrototype::getPrototypeRound);
        List<PmProjectPrototype> records = prototypeMapper.selectList(wrapper);
        if (records.isEmpty() || records.get(0).getPrototypeRound() == null)
        {
            return 1;
        }
        return records.get(0).getPrototypeRound() + 1;
    }

    private void requireDict(Set<String> allowed, String value, String label)
    {
        if (!allowed.contains(value))
        {
            throw new ServiceException(label + "取值非法：" + value);
        }
    }
}
