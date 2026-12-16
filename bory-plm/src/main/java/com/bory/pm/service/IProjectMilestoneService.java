package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.ProjectMilestone;
import com.bory.pm.domain.dto.MilestoneSaveDTO;
import com.bory.pm.domain.dto.MilestoneStatusDTO;
import java.util.List;

/**
 * 项目里程碑服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IProjectMilestoneService
{
    IPage<ProjectMilestone> pageMilestones(Page<ProjectMilestone> page, ProjectMilestone query);

    ProjectMilestone getMilestoneById(Long id);

    List<ProjectMilestone> listProjectMilestones(Long projectId);

    /** 新增里程碑：未给 milestone_code 时用 PM_MILESTONE 取号 */
    Long createMilestone(MilestoneSaveDTO dto);

    boolean updateMilestone(MilestoneSaveDTO dto);

    /** 删除里程碑：仅 PENDING/CANCELLED 允许 */
    boolean deleteMilestones(Long[] ids);

    /** 状态流转 PENDING/MISSED→ACHIEVED，PENDING→MISSED，PENDING/MISSED→CANCELLED */
    boolean changeStatus(Long id, MilestoneStatusDTO dto);
}
