package com.bory.pm.service;

import com.bory.pm.domain.vo.PmWorkbenchStatsVO;

/**
 * 项目工作台服务（只读聚合）
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmWorkbenchService
{
    /** 指定用户的工作台统计 */
    PmWorkbenchStatsVO stats(Long userId);

    /** 当前登录用户的工作台统计 */
    PmWorkbenchStatsVO stats();
}
