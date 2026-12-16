package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.ProjectIssue;
import com.bory.pm.domain.dto.IssueSaveDTO;
import com.bory.pm.domain.dto.IssueStatusDTO;
import java.util.List;

/**
 * 项目问题风险服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IProjectIssueService
{
    IPage<ProjectIssue> pageIssues(Page<ProjectIssue> page, ProjectIssue query);

    ProjectIssue getIssueById(Long id);

    /** 项目问题清单，status 为空则不过滤 */
    List<ProjectIssue> listProjectIssues(Long projectId, String status);

    /** 新增问题：PM_ISSUE 取号，状态默认 OPEN */
    Long createIssue(IssueSaveDTO dto);

    boolean updateIssue(IssueSaveDTO dto);

    /** 删除问题：仅 OPEN/CANCELLED 允许 */
    boolean deleteIssues(Long[] ids);

    /** 状态流转 OPEN→IN_PROGRESS→RESOLVED→CLOSED，OPEN/IN_PROGRESS→CANCELLED */
    boolean changeStatus(Long id, IssueStatusDTO dto);
}
