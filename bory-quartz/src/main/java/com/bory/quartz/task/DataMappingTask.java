package com.bory.quartz.task;

import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.dto.TransformResult;
import com.bory.dataproc.service.IDispatchInfoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 数据映射定时任务
 *
 * @author bory
 */
@Component("dataMappingTask")
public class DataMappingTask
{
    private static final Logger log = LoggerFactory.getLogger(DataMappingTask.class);

    @Autowired
    private IDispatchInfoService sysFieldMappingService;

    /**
     * 执行数据映射任务
     *
     * @param mappingId 映射配置ID
     */
    public void executeMapping(Long mappingId)
    {
        if (mappingId == null) return;
        log.info("开始执行数据映射任务, mappingId: {}", mappingId);
        try
        {
            DispatchInfo mapping = sysFieldMappingService.selectDispatchInfoById(mappingId);
            if (mapping == null)
            {
                log.warn("映射配置不存在, mappingId: {}", mappingId);
                return;
            }
            // 暂停开关有两处：dat_dispatch.status 与 sys_job.status，各自都能让任务停下来，也能各自被单独恢复。
            // 只在「系统监控 → 定时任务」里恢复 sys_job，不会把调度配置的暂停状态问一遍，这里补上最后一道判据。
            // 判据与 DispatchScheduleListener 注册任务时用同一条（"0".equals(status)），不另立口径。
            if (!"0".equals(mapping.getStatus()))
            {
                log.info("调度已暂停，跳过定时执行, mappingId: {}, status: {}", mappingId, mapping.getStatus());
                return;
            }

            TransformResult result = sysFieldMappingService.executeFieldMapping(mappingId);
            if (Boolean.TRUE.equals(result.getSuccess()))
            {
                log.info("数据映射任务执行成功, mappingId: {}, 成功: {}, 失败: {}",
                        mappingId, result.getSuccessCount(), result.getFailCount());
            }
            else
            {
                log.error("数据映射任务执行失败, mappingId: {}, 错误: {}",
                        mappingId, result.getMessage());
            }
        }
        catch (Exception e)
        {
            log.error("数据映射任务执行异常, mappingId: {}", mappingId, e);
        }
    }

    /**
     * 执行数据映射任务（字符串参数兼容quartz调用方式）
     *
     * @param mappingIdStr 映射配置ID字符串
     */
    public void executeMapping(String mappingIdStr)
    {
        try
        {
            Long mappingId = Long.parseLong(mappingIdStr.trim());
            executeMapping(mappingId);
        }
        catch (NumberFormatException e)
        {
            log.error("数据映射任务参数格式错误: {}", mappingIdStr, e);
        }
    }

    /**
     * 执行所有启用的数据映射任务
     */
    public void executeAllMappings()
    {
        log.info("开始执行所有数据映射任务");
        DispatchInfo query = new DispatchInfo();
        query.setStatus("0"); // 只执行启用的映射
        java.util.List<DispatchInfo> mappings = sysFieldMappingService.selectDispatchInfoList(query);

        int successCount = 0;
        int failCount = 0;
        for (DispatchInfo mapping : mappings)
        {
            try
            {
                TransformResult result = sysFieldMappingService.executeFieldMapping(mapping.getId());
                if (Boolean.TRUE.equals(result.getSuccess()))
                {
                    successCount++;
                }
                else
                {
                    failCount++;
                }
            }
            catch (Exception e)
            {
                log.error("执行映射失败, mappingId: {}", mapping.getId(), e);
                failCount++;
            }
        }

        log.info("所有数据映射任务执行完成, 成功: {}, 失败: {}", successCount, failCount);
    }
}
