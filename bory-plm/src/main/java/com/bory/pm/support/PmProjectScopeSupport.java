package com.bory.pm.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.bory.pm.service.IPmProjectService;
import java.util.List;

/**
 * PM 子资源列表/分页的项目级数据范围：显式 projectId 校验读权限，
 * 未指定时按当前用户可读项目集合过滤。
 */
public final class PmProjectScopeSupport
{
    private PmProjectScopeSupport()
    {
    }

    public static <T> void applyReadScope(LambdaQueryWrapper<T> wrapper, SFunction<T, Long> projectIdColumn,
            Long requestedProjectId, IPmProjectService projectService)
    {
        if (requestedProjectId != null)
        {
            projectService.requireProjectReadAccess(requestedProjectId);
            return;
        }
        List<Long> readableProjectIds = projectService.listReadableProjectIds();
        if (readableProjectIds == null)
        {
            return;
        }
        if (readableProjectIds.isEmpty())
        {
            wrapper.apply("1 = 0");
            return;
        }
        wrapper.in(projectIdColumn, readableProjectIds);
    }
}
