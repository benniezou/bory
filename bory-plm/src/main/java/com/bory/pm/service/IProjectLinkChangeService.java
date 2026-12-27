package com.bory.pm.service;

import java.util.List;

import com.bory.pm.domain.BusProjectLinkChange;

/**
 * 项目关联变更留痕查询服务（只读，pm-spec §4.3 行⑤：五态全部可查历史）。
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IProjectLinkChangeService
{
    /**
     * 按项目查关联变更时间线（新项目或原项目命中即返回，按变更时间倒序，上限 500 行）。
     */
    List<BusProjectLinkChange> listByProject(Long projectId);
}
