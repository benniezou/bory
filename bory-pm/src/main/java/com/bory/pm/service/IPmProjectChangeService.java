package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectChange;
import com.bory.pm.domain.dto.PmChangeSaveDTO;
import com.bory.pm.domain.dto.PmChangeStatusDTO;
import java.util.List;

/**
 * 项目变更服务（V1 只留痕，不自动回写项目数据）
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectChangeService
{
    IPage<PmProjectChange> pageChanges(Page<PmProjectChange> page, PmProjectChange query);

    PmProjectChange getChangeById(Long id);

    List<PmProjectChange> listProjectChanges(Long projectId);

    /** 新增变更：PM_CHANGE 取号，状态取字典 erp_pm_change_status 默认值 DRAFT */
    Long createChange(PmChangeSaveDTO dto);

    boolean updateChange(PmChangeSaveDTO dto);

    /** 删除变更：仅 DRAFT/CANCELLED 允许 */
    boolean deleteChanges(Long[] ids);

    /** 审批状态流转 DRAFT→SUBMITTED→APPROVED/REJECTED，REJECTED→DRAFT，DRAFT/SUBMITTED→CANCELLED */
    boolean changeStatus(Long id, PmChangeStatusDTO dto);
}
