package com.bory.pm.service;

import com.bory.pm.domain.TaskDeliverable;
import com.bory.pm.domain.dto.TaskDeliverableLinkDTO;

import java.util.List;

/**
 * 任务-交付物关系服务（pm-spec §1.4 / §3，A03 §8.1 四关系与五条完成规则）
 * <p>
 * 一期 (task_id, deliverable_id) 两列唯一（§9 C6）。完成规则落点：①任务完成以 PRODUCES
 * 且达交付要求为直接依据（listUnsatisfiedProduces）；④primary_flag 防重复计入进度
 * （同一交付物全项目仅允许一条 primary 关系）。
 *
 * @author bory
 * @date 2026-12-27
 */
public interface ITaskDeliverableService
{
    /** 任务关联的交付物关系列表 */
    List<TaskDeliverable> listByTask(Long taskId);

    /** 建立关系：四值校验、同任务同交付物唯一、primary 仅 PRODUCES 且交付物未被其他任务 primary 占用 */
    Long link(Long taskId, TaskDeliverableLinkDTO dto);

    /** 解除关系（逻辑删除） */
    boolean unlink(Long id);

    /** 任务 PRODUCES 关系中未达交付要求（既无 ACCEPTED 版本行、主档也不在有效交付状态）的交付物ID */
    List<Long> listUnsatisfiedProduces(Long taskId);
}
