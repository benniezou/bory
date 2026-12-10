package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectWorklog;

/**
 * 项目工时服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectWorklogService
{
    IPage<PmProjectWorklog> pageWorklogs(Page<PmProjectWorklog> page, PmProjectWorklog query,
                                         String beginDate, String endDate);

    PmProjectWorklog getWorklogById(Long id);

    /** 登记工时（DRAFT），确认后才回写任务实际工时 */
    Long createWorklog(PmProjectWorklog worklog);

    boolean updateWorklog(PmProjectWorklog worklog);

    boolean confirmWorklog(Long id);

    boolean voidWorklog(Long id, String reason);

    boolean deleteWorklogs(Long[] ids);
}
