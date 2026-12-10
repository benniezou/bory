package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectIssue;
import com.bory.pm.domain.dto.PmIssueSaveDTO;
import com.bory.pm.domain.dto.PmIssueStatusDTO;
import java.util.List;

/**
 * 项目问题风险服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectIssueService
{
    IPage<PmProjectIssue> pageIssues(Page<PmProjectIssue> page, PmProjectIssue query);

    PmProjectIssue getIssueById(Long id);

    /** 项目问题清单，status 为空则不过滤 */
    List<PmProjectIssue> listProjectIssues(Long projectId, String status);

    /** 新增问题：PM_ISSUE 取号，状态默认 OPEN */
    Long createIssue(PmIssueSaveDTO dto);

    boolean updateIssue(PmIssueSaveDTO dto);

    /** 删除问题：仅 OPEN/CANCELLED 允许 */
    boolean deleteIssues(Long[] ids);

    /** 状态流转 OPEN→IN_PROGRESS→RESOLVED→CLOSED，OPEN/IN_PROGRESS→CANCELLED */
    boolean changeStatus(Long id, PmIssueStatusDTO dto);
}
