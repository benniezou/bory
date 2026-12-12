package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.domain.PmProjectPrototype;
import com.bory.pm.domain.PmProjectQaLink;
import com.bory.pm.domain.dto.PmQaLinkSaveDTO;
import com.bory.pm.mapper.PmProjectPrototypeMapper;
import com.bory.pm.mapper.PmProjectQaLinkMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmQaLinkService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 试制品质检验批次关联服务实现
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

    private final PmProjectQaLinkMapper qaLinkMapper;
    private final PmProjectPrototypeMapper prototypeMapper;
    private final IPmProjectService projectService;

    public PmQaLinkServiceImpl(PmProjectQaLinkMapper qaLinkMapper,
                               PmProjectPrototypeMapper prototypeMapper,
                               IPmProjectService projectService)
    {
        this.qaLinkMapper = qaLinkMapper;
        this.prototypeMapper = prototypeMapper;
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
