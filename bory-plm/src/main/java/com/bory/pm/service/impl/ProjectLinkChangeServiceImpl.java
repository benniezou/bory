package com.bory.pm.service.impl;

import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.pm.domain.BusProjectLinkChange;
import com.bory.pm.mapper.BusProjectLinkChangeMapper;
import com.bory.pm.service.IProjectLinkChangeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 项目关联变更留痕查询实现（只读；留痕表无 update 通道，本服务也不暴露写方法，
 * 写入统一走 {@code ProjectLinkChangeRecorder} 端口）。
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class ProjectLinkChangeServiceImpl implements IProjectLinkChangeService
{
    /** 一期时间线查询上限（报表口径 D07：留痕全量 + 当前归属，暂不分页切片） */
    private static final int TIMELINE_LIMIT = 500;

    @Autowired
    private BusProjectLinkChangeMapper linkChangeMapper;

    @Override
    public List<BusProjectLinkChange> listByProject(Long projectId)
    {
        if (projectId == null)
        {
            return Collections.emptyList();
        }
        return linkChangeMapper.selectList(new LambdaQueryWrapper<BusProjectLinkChange>()
                .and(w -> w.eq(BusProjectLinkChange::getNewProjectId, projectId)
                        .or()
                        .eq(BusProjectLinkChange::getOldProjectId, projectId))
                .orderByDesc(BusProjectLinkChange::getChangeTime)
                .orderByDesc(BusProjectLinkChange::getId)
                .last("LIMIT " + TIMELINE_LIMIT));
    }
}
