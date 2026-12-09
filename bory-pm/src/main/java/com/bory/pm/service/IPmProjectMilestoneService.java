package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectMilestone;
import com.bory.pm.domain.dto.PmMilestoneSaveDTO;
import com.bory.pm.domain.dto.PmMilestoneStatusDTO;
import java.util.List;

/**
 * 项目里程碑服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectMilestoneService
{
    IPage<PmProjectMilestone> pageMilestones(Page<PmProjectMilestone> page, PmProjectMilestone query);

    PmProjectMilestone getMilestoneById(Long id);

    List<PmProjectMilestone> listProjectMilestones(Long projectId);

    /** 新增里程碑：未给 milestone_code 时用 PM_MILESTONE 取号 */
    Long createMilestone(PmMilestoneSaveDTO dto);

    boolean updateMilestone(PmMilestoneSaveDTO dto);

    /** 删除里程碑：仅 PENDING/CANCELLED 允许 */
    boolean deleteMilestones(Long[] ids);

    /** 状态流转 PENDING/MISSED→ACHIEVED，PENDING→MISSED，PENDING/MISSED→CANCELLED */
    boolean changeStatus(Long id, PmMilestoneStatusDTO dto);
}
