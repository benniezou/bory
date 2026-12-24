package com.bory.dataproc.outbound.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;

/**
 * 外呼任务查询与运维处置服务（控制层唯一入口，Mapper 不外泄）。
 *
 * @author bory
 */
public interface IApiOutboundTaskService
{
    /** 列表查询（不分页，导出与内部批量用） */
    List<ApiOutboundTask> selectTaskList(ApiOutboundTask query);

    /**
     * 分页列表：分页参数由控制层 {@code startPage()} 组装（pageSize 上限 500 在那里夹），
     * count 由分页拦截器执行，绝不在内存里分页。
     */
    IPage<ApiOutboundTask> selectTaskPage(Page<ApiOutboundTask> page, ApiOutboundTask query);

    /** 单任务详情 */
    ApiOutboundTask selectTaskById(Long taskId);

    /** 某任务的尝试轨迹（按 attempt_no 升序） */
    List<ApiOutboundAttempt> selectAttempts(Long taskId);

    /** 状态分布统计（运维页顶部卡片，只统计非终态与两类失败） */
    long countByStatus(String status, String tenantId);

    /**
     * 人工重推：仅允许从 FAILED_PERMANENT / DEAD_LETTER / CANCELLED 回到 PENDING。
     *
     * @return 1 已重推；0 状态不允许（在途或已成功）
     */
    int requeueForReplay(Long taskId, String operator);

    /** 运维取消：在途行不许取消（避免「已发出但被标记取消」） */
    int cancel(Long taskId, String operator);
}
