package com.bory.web.controller.dataproc.dispatch;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.DispatchRunProgress;
import com.bory.dataproc.domain.dto.TransformRequest;
import com.bory.dataproc.domain.dto.TransformResult;
import com.bory.dataproc.service.IDispatchInfoService;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 字段映射配置Controller
 *
 * @author bory
 */
@RestController("dataMappingConfigController")
@RequestMapping("/dispatch/info")
public class DispatchInfoController extends BaseController
{
    @Autowired
    private IDispatchInfoService sysFieldMappingService;

    @Autowired
    private IDispatchLogService sysDataMappingLogService;

    @Autowired
    private IDispatchSqlExecutorService sqlExecutorService;

    /**
     * 查询字段映射配置列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchInfo sysFieldMapping)
    {
        List<DispatchInfo> list = sysFieldMappingService.selectDispatchInfoList(sysFieldMapping);
        return getPlainTable(list);
    }

    /**
     * 获取字段映射配置详情
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sysFieldMappingService.selectDispatchInfoById(id));
    }

    /**
     * 新增字段映射配置
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:add')")
    @Log(title = "数据调度", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchInfo sysFieldMapping)
    {
        return toAjax(sysFieldMappingService.insertDispatchInfo(sysFieldMapping));
    }

    /**
     * 修改字段映射配置
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:edit')")
    @Log(title = "数据调度", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchInfo sysFieldMapping)
    {
        return toAjax(sysFieldMappingService.updateDispatchInfo(sysFieldMapping));
    }

    /**
     * 删除字段映射配置
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:remove')")
    @Log(title = "数据调度", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sysFieldMappingService.deleteDispatchInfoByIds(ids));
    }

    /**
     * 执行字段映射(阻塞式，供定时任务/小数据量使用；页面执行请走 /executeAsync)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:execute')")
    @Log(title = "数据调度执行", businessType = BusinessType.OTHER)
    @PostMapping("/execute/{id}")
    public AjaxResult execute(@PathVariable Long id)
    {
        TransformResult result = sysFieldMappingService.executeFieldMapping(id);
        return result.getSuccess() ? success(result) : error(result.getMessage());
    }

    /**
     * 试跑字段映射（dry-run：只读源、只校验目标，产出执行计划，不写入）
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:execute')")
    @PostMapping("/dryRun/{id}")
    public AjaxResult dryRun(@PathVariable Long id)
    {
        // 试跑发现问题也要把计划返回给前端展示，故不按 success 分支返回 error
        return success(sysFieldMappingService.dryRunFieldMapping(id));
    }

    /**
     * 异步执行字段映射：立即返回批次ID，前端凭 batchId 轮询进度/取消。
     *
     * <p>几万行的批次用同步接口会撞网关超时，且用户看不到中间进展，
     * 只能盯着转圈的按钮——所以列表页的执行入口统一走这里。</p>
     *
     * @param forceFull true=忽略增量配置整表重搬(全量重跑)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:execute')")
    @Log(title = "数据调度执行", businessType = BusinessType.OTHER)
    @PostMapping("/executeAsync/{id}")
    public AjaxResult executeAsync(@PathVariable Long id,
                                   @RequestParam(defaultValue = "false") boolean forceFull)
    {
        Long batchId = sysFieldMappingService.executeFieldMappingAsync(id, forceFull);
        AjaxResult ajax = success();
        // 雪花ID 19 位超出 JS Number 安全整数(2^53)，直接给数字会被浏览器四舍五入，
        // 前端拿这个号轮询/取消就永远对不上，只能拿到「批次不存在或已过期清理」
        ajax.put("batchId", String.valueOf(batchId));
        ajax.put("msg", forceFull ? "已提交全量重跑" : "已提交同步任务");
        return ajax;
    }

    /**
     * 查询批次实时进度(内存快照优先，已结束/重启后回落到 dispatch_run_log)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/progress/{batchId}")
    public AjaxResult progress(@PathVariable Long batchId)
    {
        DispatchRunProgress progress = sysFieldMappingService.getRunProgress(batchId);
        return progress == null ? error("批次不存在或已过期清理") : success(progress);
    }

    /**
     * 取消正在执行的批次：当前批写完后停止，已提交数据不回滚，水位不推进
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:execute')")
    @Log(title = "数据调度取消", businessType = BusinessType.OTHER)
    @PostMapping("/cancel/{batchId}")
    public AjaxResult cancel(@PathVariable Long batchId)
    {
        return sysFieldMappingService.cancelRun(batchId)
                ? success("已发送取消信号，当前批次结束后停止")
                : error("该批次已不在执行中，无需取消");
    }

    /**
     * 重置增量水位(修数据/回改导致漏同步时使用)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:edit')")
    @Log(title = "数据调度同步位置重置", businessType = BusinessType.UPDATE)
    @PostMapping("/resetWm/{id}")
    public AjaxResult resetWm(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body)
    {
        String value = body == null || body.get("wmValue") == null ? null : String.valueOf(body.get("wmValue"));
        sysFieldMappingService.resetWatermark(id, value);
        return success(StringUtils.isEmpty(value) ? "同步位置已清空，下次增量将从头开始" : "同步位置已设置为 " + value);
    }

    /**
     * 可选水位列(带类型/注释与推荐标记)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/wmCandidates/{id}")
    public AjaxResult wmCandidates(@PathVariable Long id)
    {
        return success(sysFieldMappingService.wmCandidates(id));
    }

    /**
     * 失效数据源/表结构元数据缓存(改完 dispatch_source 或目标表 DDL 后即时生效，不必等缓存过期)
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @PostMapping("/clearCache")
    public AjaxResult clearCache()
    {
        sqlExecutorService.clearMetadataCache();
        return success("元数据缓存已清空");
    }

    /**
     * 预览字段映射转换结果
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @PostMapping("/preview")
    public AjaxResult preview(@RequestBody TransformRequest request)
    {
        TransformResult result = sysFieldMappingService.previewFieldMapping(request);
        return result.getSuccess() ? success(result) : error(result.getMessage());
    }

    /**
     * 获取字段映射的执行日志
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:query')")
    @GetMapping("/logs/{dispatchId}")
    public AjaxResult getLogs(@PathVariable("dispatchId") Long dispatchId)
    {
        List<DispatchLog> logs = sysDataMappingLogService.selectDispatchLogByMappingId(dispatchId);
        return success(logs);
    }

    /**
     * 获取转换规则列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:info:list')")
    @GetMapping("/transformRules")
    public AjaxResult getTransformRules()
    {
        Map<String, Object> result = new HashMap<>();
        
        // 转换规则
        Map<String, String> transformRules = new HashMap<>();
        transformRules.put("UPPERCASE", "转大写");
        transformRules.put("LOWERCASE", "转小写");
        transformRules.put("TRIM", "去空格");
        transformRules.put("REPLACE_SPACE", "空格转下划线");
        transformRules.put("REMOVE_SPACE", "删除空格");
        transformRules.put("TO_NUMBER", "转数字");
        transformRules.put("TO_INTEGER", "转整数");
        transformRules.put("TO_BOOLEAN", "转布尔");
        transformRules.put("DATE_FORMAT", "日期格式化");
        transformRules.put("PREFIX", "添加前缀");
        transformRules.put("SUFFIX", "添加后缀");
        transformRules.put("MD5", "MD5加密");
        result.put("transformRules", transformRules);
        
        // 操作类型
        Map<String, String> operationTypes = new HashMap<>();
        operationTypes.put("NONE", "无限制");
        operationTypes.put("TRANSFORM", "转换规则");
        operationTypes.put("FORMULA", "函数公式");
        operationTypes.put("MAPPING", "值映射");
        result.put("operationTypes", operationTypes);
        
        return success(result);
    }
}
