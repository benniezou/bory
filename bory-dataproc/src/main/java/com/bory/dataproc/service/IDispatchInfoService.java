package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.dto.DispatchRunProgress;
import com.bory.dataproc.domain.dto.TransformRequest;
import com.bory.dataproc.domain.dto.TransformResult;

import java.util.List;
import java.util.Map;

/**
 * 字段映射配置Service接口
 *
 * @author bory
 */
public interface IDispatchInfoService
{
    /**
     * 查询字段映射配置
     *
     * @param id 字段映射配置ID
     * @return 字段映射配置
     */
    DispatchInfo selectDispatchInfoById(Long id);

    /**
     * 查询字段映射配置列表
     *
     * @param sysFieldMapping 字段映射配置
     * @return 字段映射配置集合
     */
    List<DispatchInfo> selectDispatchInfoList(DispatchInfo sysFieldMapping);

    /**
     * 新增字段映射配置
     *
     * @param sysFieldMapping 字段映射配置
     * @return 结果
     */
    int insertDispatchInfo(DispatchInfo sysFieldMapping);

    /**
     * 修改字段映射配置
     *
     * @param sysFieldMapping 字段映射配置
     * @return 结果
     */
    int updateDispatchInfo(DispatchInfo sysFieldMapping);

    /**
     * 批量删除字段映射配置
     *
     * @param ids 需要删除的字段映射配置ID
     * @return 结果
     */
    int deleteDispatchInfoByIds(Long[] ids);

    /**
     * 删除字段映射配置信息
     *
     * @param id 字段映射配置ID
     * @return 结果
     */
    int deleteDispatchInfoById(Long id);

    /**
     * 执行字段映射
     *
     * @param id 字段映射配置ID
     * @return 执行结果
     */
    TransformResult executeFieldMapping(Long id);

    /**
     * 执行字段映射并显式标注触发来源（写入 dat_run_log.trigger_source）。
     *
     * <p>失败批次重跑（人工补偿）必须走本入口并传
     * {@link com.bory.dataproc.domain.DispatchLog#TRIGGER_REPLAY}，
     * 否则补偿执行与日常手工执行在日志里不可分辨（Q073/BORY-12-0148）。
     * 仅接受白名单来源(REPLAY/API)，未知值回落到登录态推断。</p>
     *
     * @param id            字段映射配置ID
     * @param triggerSource 触发来源覆盖值；null 时按登录态推断 MANUAL/JOB
     * @return 执行结果
     */
    TransformResult executeFieldMapping(Long id, String triggerSource);

    /**
     * 异步执行字段映射：立即返回批次ID(dat_run_log.id)，由独立线程池推进，
     * 前端凭批次ID轮询进度、必要时取消。
     *
     * @param id        字段映射配置ID
     * @param forceFull 强制全量重跑(忽略已保存的增量模式与当前水位，成功后仍会推进水位)
     * @return 批次ID
     */
    Long executeFieldMappingAsync(Long id, boolean forceFull);

    /**
     * 查询某次同步的实时进度。
     *
     * <p>内存中还在跟踪的批次返回逐批累计的实时值；已结束或服务已重启的批次
     * 回落到 dat_run_log 的历史快照，保证前端总能拿到一个可渲染的结果。</p>
     *
     * @param runId 批次ID
     * @return 进度快照，批次不存在时返回 null
     */
    DispatchRunProgress getRunProgress(Long runId);

    /**
     * 取消正在执行的批次(当前批次写完并回滚未提交部分后停止，水位不推进)。
     *
     * @param runId 批次ID
     * @return 是否成功投递取消信号
     */
    boolean cancelRun(Long runId);

    /**
     * 重置增量水位。
     *
     * @param id    字段映射配置ID
     * @param value 新的水位值；为空表示清空，下次增量执行将从"首次起点"重新开始
     * @return 更新条数
     */
    int resetWatermark(Long id, String value);

    /**
     * 列出可作为增量水位的源端候选列(带类型与推荐标记)，供同步策略面板选择。
     *
     * @param id 字段映射配置ID
     * @return 候选列列表，每项含 column/dataType/wmKind/recommended/comment
     */
    List<Map<String, Object>> wmCandidates(Long id);

    /**
     * 试跑字段映射：只读源、只校验目标表/列/匹配键，产出执行计划，不写入任何数据
     *
     * @param id 字段映射配置ID
     * @return 试跑结果（含执行计划 plan）
     */
    TransformResult dryRunFieldMapping(Long id);

    /**
     * 预览字段映射转换结果
     *
     * @param request 预览请求
     * @return 预览结果
     */
    TransformResult previewFieldMapping(TransformRequest request);
}
