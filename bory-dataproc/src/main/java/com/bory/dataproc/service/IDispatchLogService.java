package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.DataMappingRequest;

import java.util.Date;
import java.util.List;

/**
 * 数据映射执行日志Service接口
 *
 * @author bory
 */
public interface IDispatchLogService
{
    /**
     * 不属于任何调度单的写入方用的虚拟 mapping_id。
     *
     * <p>dat_run_log.dispatch_id 是 NOT NULL，而「数据开发手动映射」与「BOM 一趟同步」都不在
     * dat_dispatch 里，没有真实调度 id 可填。留空则整行落不进（原先 BOM 那行就是这么静默失败的），
     * 给一个稳定标识才能在这张表里按归属归堆、下钻；取值与雪花 id、42 段配置 id 都不重叠，
     * 对它们点「重跑」会明确报「字段映射配置不存在」，不会误触发别的调度。</p>
     */
    long VIRTUAL_MAPPING_MANUAL = 9000000000000001L;

    /** BOM 一趟同步的虚拟 mapping_id（见 VIRTUAL_MAPPING_MANUAL 说明） */
    long VIRTUAL_MAPPING_BOM_SYNC = 9000000000000002L;

    /**
     * 查询执行日志列表
     *
     * @param log 执行日志
     * @return 执行日志集合
     */
    List<DispatchLog> selectDispatchLogList(DispatchLog log);

    /**
     * 根据映射配置ID查询执行日志
     *
     * @param mappingId 映射配置ID
     * @return 执行日志集合
     */
    List<DispatchLog> selectDispatchLogByMappingId(Long mappingId);

    /**
     * 新增执行日志
     *
     * @param log 执行日志
     * @return 结果
     */
    int insertDispatchLog(DispatchLog log);

    /**
     * 按主键更新执行日志（异步/增量执行过程中回写进度与终态）
     *
     * @param log 执行日志（必须带 id）
     * @return 结果
     */
    int updateDispatchLog(DispatchLog log);

    /**
     * 落一批「被跳过的行」明细到 dat_run_error，挂在本次批次下。
     *
     * <p>批次日志只留首条错误做概览，逐行的定位串和库里的原话落这张表——
     * 修主数据的人要看得见到底是哪几行没进去。条数在请求侧已封顶，这里不再限。</p>
     *
     * @param runLogId   本次批次 dat_run_log.id
     * @param rowErrors  引擎收集到的丢弃行(顺序即写入顺序)
     * @return 实际写入条数
     */
    int insertRunErrors(Long runLogId, List<DataMappingRequest.RowError> rowErrors);

    /**
     * 按主键查询执行日志
     *
     * @param id 日志ID
     * @return 执行日志，不存在返回 null
     */
    DispatchLog selectDispatchLogById(Long id);

    /**
     * 清理超期运行日志（dat_run_log 无逻辑删除列，物理删除）
     *
     * @param keepDays 保留天数，<=0 表示不清理
     * @return 删除条数
     */
    int purgeDispatchLogs(int keepDays);

    /**
     * 把中断后残留的"运行中"日志收敛为失败，避免日志长期停在假运行态
     *
     * @param olderThan 开始时间早于该时刻的运行中日志视为已中断
     * @return 更新条数
     */
    int failStaleRunningLogs(Date olderThan);
}
