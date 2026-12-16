package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.domain.dto.PmQaLinkSaveDTO;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.PmProjectQaLink;
import com.bory.pm.mapper.PmProjectPrototypeMapper;
import com.bory.pm.mapper.PmProjectQaLinkMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmQaLinkService;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.Inspection.mapper.InspectionTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 试制品质检验批次关联服务实现
 * <p>
 * 检验批次（Q118）：引用 qm_inspection_task（检验任务即批次粒度，inspection_type 与
 * link_type 同域），落库前校验存在、未取消且类型一致，并快照检验任务单号。
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmQaLinkServiceImpl implements IPmQaLinkService
{
    /** erp_pm_qa_link_type 字典值 */
    private static final Set<String> LINK_TYPES = Set.of("IQC", "IPQC", "FQC", "OQC");
    /** 字典默认值（is_default=Y） */
    private static final String DEFAULT_LINK_TYPE = "IQC";
    /** bory-qms 检验任务状态：取消态任务不允许新建关联（Q118） */
    private static final String TASK_STATUS_CANCELLED = "CANCELLED";

    private final PmProjectQaLinkMapper qaLinkMapper;
    private final PmProjectPrototypeMapper prototypeMapper;
    private final InspectionTaskMapper inspectionTaskMapper;
    private final IPmProjectService projectService;

    public PmQaLinkServiceImpl(PmProjectQaLinkMapper qaLinkMapper,
                               PmProjectPrototypeMapper prototypeMapper,
                               InspectionTaskMapper inspectionTaskMapper,
                               IPmProjectService projectService)
    {
        this.qaLinkMapper = qaLinkMapper;
        this.prototypeMapper = prototypeMapper;
        this.inspectionTaskMapper = inspectionTaskMapper;
        this.projectService = projectService;
    }

    @Override
    public List<PmProjectQaLink> listQaLinks(Long projectId, Long prototypeId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectQaLink> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectQaLink::getProjectId, projectId)
                .eq(prototypeId != null, PmProjectQaLink::getPrototypeId, prototypeId)
                .orderByDesc(PmProjectQaLink::getLinkedAt);
        return qaLinkMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long linkQa(PmQaLinkSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (dto.getPrototypeId() == null || dto.getPrototypeId() <= 0)
        {
            throw new ServiceException("试制记录ID必须为正整数");
        }
        if (dto.getInspLotId() == null || dto.getInspLotId() <= 0)
        {
            throw new ServiceException("品质检验批次ID必须为正整数");
        }
        projectService.requireEditableProject(dto.getProjectId());
        PmProjectPrototype prototype = prototypeMapper.selectById(dto.getPrototypeId());
        if (prototype == null || !Objects.equals(prototype.getProjectId(), dto.getProjectId()))
        {
            throw new ServiceException("试制记录不存在或不属于该项目");
        }
        String linkType = StringUtils.hasText(dto.getLinkType()) ? dto.getLinkType() : DEFAULT_LINK_TYPE;
        if (!LINK_TYPES.contains(linkType))
        {
            throw new ServiceException("检验关联类型取值非法：" + linkType);
        }
        // Q118：跨模块引用守卫——检验批次必须对应 bory-qms 存在且未取消的检验任务，且类型与关联类型一致
        InspectionTask inspTask = inspectionTaskMapper.selectById(dto.getInspLotId());
        if (inspTask == null)
        {
            throw new ServiceException("品质检验批次不存在或已删除：" + dto.getInspLotId());
        }
        if (TASK_STATUS_CANCELLED.equals(inspTask.getTaskStatus()))
        {
            throw new ServiceException("检验任务「" + inspTask.getTaskNo() + "」已取消，不能关联项目");
        }
        if (StringUtils.hasText(inspTask.getInspectionType())
                && !Objects.equals(linkType, inspTask.getInspectionType()))
        {
            throw new ServiceException("检验关联类型与检验任务类型不一致：任务为 "
                    + inspTask.getInspectionType() + "，关联为 " + linkType);
        }
        LambdaQueryWrapper<PmProjectQaLink> dupWrapper = Wrappers.lambdaQuery();
        dupWrapper.eq(PmProjectQaLink::getProjectId, dto.getProjectId())
                .eq(PmProjectQaLink::getPrototypeId, dto.getPrototypeId())
                .eq(PmProjectQaLink::getInspLotId, dto.getInspLotId());
        if (qaLinkMapper.selectCount(dupWrapper) > 0)
        {
            throw new ServiceException("该检验批次已关联到本试制记录");
        }
        PmProjectQaLink link = new PmProjectQaLink();
        link.setProjectId(dto.getProjectId());
        link.setPrototypeId(dto.getPrototypeId());
        link.setInspLotId(dto.getInspLotId());
        link.setLinkType(linkType);
        link.setInspTaskNo(inspTask.getTaskNo());
        link.setLinkedAt(LocalDateTime.now());
        link.setLinkedBy(SecurityUtils.getUserId());
        link.setRemark(dto.getRemark());
        qaLinkMapper.insert(link);
        return link.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlinkQa(Long id)
    {
        PmProjectQaLink link = qaLinkMapper.selectById(id);
        if (link == null)
        {
            throw new ServiceException("检验批次关联不存在或已删除");
        }
        projectService.requireEditableProject(link.getProjectId());
        qaLinkMapper.deleteById(id);
        return true;
    }
}
