package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.ProjectCostRecord;
import com.bory.pm.domain.ProjectIssue;
import com.bory.pm.domain.ProjectMilestone;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectWorklog;
import com.bory.pm.domain.vo.ProjectWorkbenchStatsVO;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectMapper;
import com.bory.pm.mapper.ProjectMilestoneMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.ProjectWorklogMapper;
import com.bory.pm.service.IProjectWorkbenchService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 项目工作台服务实现（只读聚合，不做数据写操作）
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ProjectWorkbenchServiceImpl implements IProjectWorkbenchService
{
    /** 待办任务列表最多返回条数 */
    private static final int MY_TODO_LIMIT = 10;
    /** 即将到期里程碑列表最多返回条数 */
    private static final int MILESTONE_LIMIT = 10;
    /** 里程碑即将到期窗口天数 */
    private static final int MILESTONE_WINDOW_DAYS = 30;
    /** 里程碑状态：已达成（字典 erp_pm_milestone_status） */
    private static final String MILESTONE_ACHIEVED = "ACHIEVED";
    /** 里程碑状态：已取消（字典 erp_pm_milestone_status） */
    private static final String MILESTONE_CANCELLED = "CANCELLED";

    private final ProjectMapper projectMapper;
    private final ProjectTaskMapper taskMapper;
    private final ProjectIssueMapper issueMapper;
    private final ProjectCostRecordMapper costRecordMapper;
    private final ProjectMilestoneMapper milestoneMapper;
    private final ProjectWorklogMapper worklogMapper;

    public ProjectWorkbenchServiceImpl(ProjectMapper projectMapper,
                                  ProjectTaskMapper taskMapper,
                                  ProjectIssueMapper issueMapper,
                                  ProjectCostRecordMapper costRecordMapper,
                                  ProjectMilestoneMapper milestoneMapper,
                                  ProjectWorklogMapper worklogMapper)
    {
        this.projectMapper = projectMapper;
        this.taskMapper = taskMapper;
        this.issueMapper = issueMapper;
        this.costRecordMapper = costRecordMapper;
        this.milestoneMapper = milestoneMapper;
        this.worklogMapper = worklogMapper;
    }

    @Override
    public ProjectWorkbenchStatsVO stats()
    {
        return stats(SecurityUtils.getUserId());
    }

    @Override
    public ProjectWorkbenchStatsVO stats(Long userId)
    {
        ProjectWorkbenchStatsVO vo = new ProjectWorkbenchStatsVO();
        vo.setActiveProjectCount(countActiveProjects());
        vo.setMyProjectCount(countMyProjects(userId));
        vo.setProjectStatusCounts(listProjectStatusCounts());
        vo.setTaskStatusCounts(listTaskStatusCounts());
        vo.setOpenIssueCount(countOpenIssues(false));
        vo.setSevereOpenIssueCount(countOpenIssues(true));
        vo.setPendingCostCount(countPendingCostRecords());
        vo.setUpcomingMilestones(listUpcomingMilestones());

        int todoTaskCount = 0;
        List<ProjectTask> todoTasks = new ArrayList<>();
        BigDecimal monthHours = BigDecimal.ZERO;
        if (userId != null)
        {
            todoTaskCount = Math.toIntExact(taskMapper.selectCount(todoTaskQuery(userId)));
            QueryWrapper<ProjectTask> pageQuery = todoTaskQuery(userId);
            // planned_end_at 为空的排在最后（MySQL ASC 默认空值在前，用表达式排序修正）
            pageQuery.orderByAsc("planned_end_at is null", "planned_end_at");
            todoTasks = taskMapper.selectPage(new Page<>(1, MY_TODO_LIMIT), pageQuery).getRecords();
            monthHours = sumMyMonthWorklogHours(userId);
        }
        vo.setMyTodoTaskCount(todoTaskCount);
        vo.setMyTodoTasks(todoTasks);
        vo.setMyMonthWorklogHours(monthHours);
        return vo;
    }

    /** 进行中项目数 */
    private int countActiveProjects()
    {
        LambdaQueryWrapper<Project> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(Project::getStatus, ProjectConstants.PROJECT_ACTIVE);
        return Math.toIntExact(projectMapper.selectCount(wrapper));
    }

    /** 我的项目数：负责人 或 有效项目成员 */
    private int countMyProjects(Long userId)
    {
        if (userId == null)
        {
            return 0;
        }
        LambdaQueryWrapper<Project> wrapper = Wrappers.lambdaQuery();
        wrapper.and(w -> w.eq(Project::getOwnerUserId, userId)
                .or()
                .inSql(Project::getId, memberProjectIdSql(userId)));
        return Math.toIntExact(projectMapper.selectCount(wrapper));
    }

    /** 我的项目子查询：userId 为 Long，只拼接数值，不拼接用户输入文本 */
    private String memberProjectIdSql(Long userId)
    {
        return "select project_id from pm_project_member where user_id = " + userId
                + " and member_status = '" + ProjectConstants.MEMBER_ACTIVE + "' and is_deleted = 0";
    }

    /** 项目按状态分组计数（逻辑删除条件由 MyBatis-Plus 自动追加） */
    private List<ProjectWorkbenchStatsVO.StatusCount> listProjectStatusCounts()
    {
        QueryWrapper<Project> query = new QueryWrapper<>();
        query.select("status AS code", "COUNT(*) AS cnt").groupBy("status");
        return toStatusCounts(projectMapper.selectMaps(query));
    }

    /** 任务按状态分组计数（逻辑删除条件由 MyBatis-Plus 自动追加） */
    private List<ProjectWorkbenchStatsVO.StatusCount> listTaskStatusCounts()
    {
        QueryWrapper<ProjectTask> query = new QueryWrapper<>();
        query.select("status AS code", "COUNT(*) AS cnt").groupBy("status");
        return toStatusCounts(taskMapper.selectMaps(query));
    }

    private List<ProjectWorkbenchStatsVO.StatusCount> toStatusCounts(List<Map<String, Object>> rows)
    {
        List<ProjectWorkbenchStatsVO.StatusCount> counts = new ArrayList<>();
        if (rows == null)
        {
            return counts;
        }
        for (Map<String, Object> row : rows)
        {
            Object code = columnValue(row, "code");
            if (code == null)
            {
                continue;
            }
            Object cnt = columnValue(row, "cnt");
            counts.add(new ProjectWorkbenchStatsVO.StatusCount(String.valueOf(code),
                    cnt instanceof Number number ? number.intValue() : 0));
        }
        return counts;
    }

    /** 兼容驱动返回列名大小写差异 */
    private Object columnValue(Map<String, Object> row, String key)
    {
        if (row.containsKey(key))
        {
            return row.get(key);
        }
        for (Map.Entry<String, Object> entry : row.entrySet())
        {
            if (key.equalsIgnoreCase(entry.getKey()))
            {
                return entry.getValue();
            }
        }
        return null;
    }

    /** 我的待办任务：未完成任务 且（负责人 或 有效任务成员） */
    private QueryWrapper<ProjectTask> todoTaskQuery(Long userId)
    {
        QueryWrapper<ProjectTask> query = new QueryWrapper<>();
        query.in("status", ProjectConstants.TASK_TODO, ProjectConstants.TASK_IN_PROGRESS, ProjectConstants.TASK_BLOCKED)
                .and(w -> w.eq("owner_user_id", userId)
                        .or()
                        .inSql("id", taskMemberTaskIdSql(userId)));
        return query;
    }

    /** 任务成员子查询：userId 为 Long，只拼接数值，不拼接用户输入文本 */
    private String taskMemberTaskIdSql(Long userId)
    {
        return "select task_id from pm_project_task_member where user_id = " + userId
                + " and member_status = '" + ProjectConstants.MEMBER_ACTIVE + "' and is_deleted = 0";
    }

    /** 未关闭问题数；severe=true 时仅统计 HIGH/CRITICAL */
    private int countOpenIssues(boolean severe)
    {
        LambdaQueryWrapper<ProjectIssue> wrapper = Wrappers.lambdaQuery();
        wrapper.notIn(ProjectIssue::getStatus, ProjectConstants.ISSUE_RESOLVED,
                ProjectConstants.ISSUE_CLOSED, ProjectConstants.ISSUE_CANCELLED);
        if (severe)
        {
            wrapper.in(ProjectIssue::getSeverity, ProjectConstants.ISSUE_SEVERE);
        }
        return Math.toIntExact(issueMapper.selectCount(wrapper));
    }

    /** 待确认成本记录数（非已确认、非作废） */
    private int countPendingCostRecords()
    {
        LambdaQueryWrapper<ProjectCostRecord> wrapper = Wrappers.lambdaQuery();
        wrapper.notIn(ProjectCostRecord::getApprovalStatus, ProjectConstants.COST_CONFIRMED, ProjectConstants.COST_VOID);
        return Math.toIntExact(costRecordMapper.selectCount(wrapper));
    }

    /** 未来30天内、未达成未取消的里程碑，按计划日期升序最多10条 */
    private List<ProjectMilestone> listUpcomingMilestones()
    {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<ProjectMilestone> wrapper = Wrappers.lambdaQuery();
        wrapper.ge(ProjectMilestone::getPlannedDate, today)
                .le(ProjectMilestone::getPlannedDate, today.plusDays(MILESTONE_WINDOW_DAYS))
                .notIn(ProjectMilestone::getStatus, MILESTONE_ACHIEVED, MILESTONE_CANCELLED)
                .orderByAsc(ProjectMilestone::getPlannedDate)
                .last("LIMIT " + MILESTONE_LIMIT);
        return milestoneMapper.selectList(wrapper);
    }

    /** 我本月已确认工时合计 */
    private BigDecimal sumMyMonthWorklogHours(Long userId)
    {
        QueryWrapper<ProjectWorklog> query = new QueryWrapper<>();
        query.select("COALESCE(SUM(work_hours), 0) AS total")
                .eq("user_id", userId)
                .eq("record_status", ProjectConstants.WORKLOG_CONFIRMED)
                .ge("work_date", LocalDate.now().withDayOfMonth(1));
        List<Map<String, Object>> rows = worklogMapper.selectMaps(query);
        if (rows == null || rows.isEmpty())
        {
            return BigDecimal.ZERO;
        }
        Object total = columnValue(rows.get(0), "total");
        return total == null ? BigDecimal.ZERO : new BigDecimal(total.toString());
    }
}
