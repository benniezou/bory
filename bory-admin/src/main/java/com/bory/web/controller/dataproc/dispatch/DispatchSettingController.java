package com.bory.web.controller.dataproc.dispatch;

import com.bory.common.annotation.Log;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.service.IScheduleJobService;
import com.bory.system.domain.Config;
import com.bory.system.service.IConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配置中心 Controller
 * 复用 sys_config（di. 前缀键）与 Quartz sys_job（DI 调度运行态），不建新表。
 * 跨 bory-system(配置) 与 bory-quartz(任务) 聚合，故置于 bory-admin。
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/setting")
public class DispatchSettingController extends BaseController
{
    private static final Logger log = LoggerFactory.getLogger(DispatchSettingController.class);

    /** DI 配置中心允许读写的 sys_config 键（有序） */
    private static final String[] DI_KEYS = { "di.cache.enabled", "di.cache.ttl", "di.sync.threads" };

    /** 数据调度自动注册的 Quartz 任务组名（与 DispatchInfoServiceImpl 保持一致） */
    private static final String DI_JOB_GROUP = "DI_DISPATCH";

    @Autowired
    private IConfigService configService;
    @Autowired
    private IScheduleJobService jobService;

    /**
     * 读取 DI 配置项 + 连接池协调提示
     */
    @PreAuthorize("@ss.hasPermi('dispatch:setting:query')")
    @GetMapping("/config")
    public AjaxResult getConfig()
    {
        Map<String, Object> map = new LinkedHashMap<>();
        for (String key : DI_KEYS)
        {
            map.put(key, configService.selectConfigByKey(key));
        }
        String threads = configService.selectConfigByKey("di.sync.threads");
        map.put("hint", "并发线程数(" + threads + ") × 每任务连接数 应 ≤ 数据源 pool_max_size，避免连接耗尽");
        return success(map);
    }

    /**
     * 保存 DI 配置项（仅允许白名单键）
     */
    @PreAuthorize("@ss.hasPermi('dispatch:setting:edit')")
    @Log(title = "配置中心-参数", businessType = BusinessType.UPDATE)
    @PutMapping("/config")
    public AjaxResult updateConfig(@RequestBody Map<String, String> body)
    {
        int updated = 0;
        for (String key : DI_KEYS)
        {
            if (body.containsKey(key))
            {
                updated += updateByKey(key, body.get(key));
            }
        }
        return success("已更新 " + updated + " 项配置");
    }

    /**
     * 列出 DI 相关 Quartz 定时任务运行态
     */
    @PreAuthorize("@ss.hasPermi('dispatch:setting:list')")
    @GetMapping("/jobs")
    public AjaxResult jobs()
    {
        ScheduleJob query = new ScheduleJob();
        query.setJobGroup(DI_JOB_GROUP);
        List<ScheduleJob> all = jobService.selectJobList(query);
        List<ScheduleJob> di = new ArrayList<>();
        if (all != null)
        {
            for (ScheduleJob j : all)
            {
                if (DI_JOB_GROUP.equals(j.getJobGroup()))
                {
                    di.add(j);
                }
            }
        }
        return success(di);
    }

    /**
     * 暂停/恢复 DI 定时任务
     */
    @PreAuthorize("@ss.hasPermi('dispatch:setting:execute')")
    @Log(title = "配置中心-任务状态", businessType = BusinessType.UPDATE)
    @PutMapping("/job/status")
    public AjaxResult changeJobStatus(@RequestBody ScheduleJob job)
    {
        ScheduleJob db = jobService.selectJobById(job.getJobId());
        if (db == null || !DI_JOB_GROUP.equals(db.getJobGroup()))
        {
            return error("DI 调度任务不存在");
        }
        // 只接受 0（恢复）/1（暂停）：其它取值若不拦，changeStatus 会静默 0 行并报成功
        String status = job.getStatus();
        if (!ScheduleConstants.Status.NORMAL.getValue().equals(status)
                && !ScheduleConstants.Status.PAUSE.getValue().equals(status))
        {
            return error("非法的任务状态: " + status);
        }
        db.setStatus(status);
        try
        {
            jobService.changeStatus(db);
        }
        catch (Exception e)
        {
            log.warn("修改 DI 调度任务状态失败：jobId={}, jobName={}, status={}",
                    db.getJobId(), db.getJobName(), status, e);
            return error("状态修改失败: " + e.getMessage());
        }
        return success();
    }

    /**
     * 立即执行一次 DI 定时任务
     */
    @PreAuthorize("@ss.hasPermi('dispatch:setting:execute')")
    @Log(title = "配置中心-任务执行", businessType = BusinessType.OTHER)
    @PostMapping("/job/run/{jobId}")
    public AjaxResult runJob(@PathVariable Long jobId)
    {
        ScheduleJob db = jobService.selectJobById(jobId);
        if (db == null || !DI_JOB_GROUP.equals(db.getJobGroup()))
        {
            return error("DI 调度任务不存在");
        }
        try
        {
            boolean ok = jobService.run(db);
            return ok ? success("已触发执行") : error("任务未调度，无法立即执行");
        }
        catch (Exception e)
        {
            log.warn("立即执行 DI 调度任务失败：jobId={}, jobName={}", jobId, db.getJobName(), e);
            return error("执行失败: " + e.getMessage());
        }
    }

    /** 按 configKey 精确更新 sys_config 值 */
    private int updateByKey(String key, String value)
    {
        Config q = new Config();
        q.setConfigKey(key);
        List<Config> list = configService.selectConfigList(q);
        if (list != null)
        {
            for (Config c : list)
            {
                if (key.equals(c.getConfigKey()))
                {
                    c.setConfigValue(value);
                    return configService.updateConfig(c);
                }
            }
        }
        return 0;
    }
}
