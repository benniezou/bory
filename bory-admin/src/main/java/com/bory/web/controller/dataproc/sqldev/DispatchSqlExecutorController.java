package com.bory.web.controller.dataproc.sqldev;

import jakarta.validation.Valid;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * SQL执行器Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/sqldev/executor")
public class DispatchSqlExecutorController extends BaseController
{
    private static final Logger log = LoggerFactory.getLogger(DispatchSqlExecutorController.class);

    @Autowired
    private IDispatchSqlExecutorService sqlExecutorService;

    @Autowired
    private IDispatchLogService runLogService;

    /**
     * 获取已配置的数据源列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/dataSources")
    public AjaxResult listDataSources()
    {
        return success(sqlExecutorService.listDataSources());
    }

    /**
     * 获取指定数据源下的数据库列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/databases/{sourceName}")
    public AjaxResult listDatabases(@PathVariable String sourceName)
    {
        return success(sqlExecutorService.listDatabases(sourceName));
    }

    /**
     * 获取指定数据库下的表列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/tables")
    public AjaxResult listTables(@RequestParam String sourceName, @RequestParam String databaseName)
    {
        return success(sqlExecutorService.listTables(sourceName, databaseName));
    }

    /**
     * 获取表的列信息
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/columns")
    public AjaxResult listTableColumns(@RequestParam String sourceName,
                                       @RequestParam String databaseName,
                                       @RequestParam String tableName)
    {
        return success(sqlExecutorService.listTableColumns(sourceName, databaseName, tableName));
    }

    /**
     * 执行SQL查询
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:execute')")
    @PostMapping("/execute")
    public AjaxResult executeSql(@Valid @RequestBody SqlExecuteRequest request)
    {
        // 交互式SQL开发为只读预览入口，服务端强制只读，忽略客户端传入的 readOnly 值
        request.setReadOnly(true);
        SqlExecuteResult result = sqlExecutorService.executeSql(request);
        if (result.getSuccess())
        {
            return success(result);
        }
        else
        {
            return error(result.getErrorMsg());
        }
    }

    /**
     * 执行数据映射（手动一次性执行）
     *
     * <p>这是执行器里唯一的写入口，且不经过调度引擎，所以留痕要在这里自己补齐：
     * 操作日志切面让「谁在什么时候往哪张表写了多少行」进 sys_oper_log，dispatch_run_log 让同一件事
     * 出现在同步运行日志页。两处都不写的话，一次成功落库在库里查不到任何痕迹，
     * 而退役这个端点要另行拍板（前端已无调用，但权限已授出），这里先按「留痕」处理。</p>
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:execute')")
    @Log(title = "数据开发-数据映射", businessType = BusinessType.OTHER)
    @PostMapping("/dataMapping")
    public AjaxResult executeDataMapping(@Valid @RequestBody DataMappingRequest request)
    {
        long begin = System.currentTimeMillis();
        Date startTime = new Date();
        try
        {
            Map<String, Object> result = sqlExecutorService.executeDataMapping(request);
            writeManualMappingLog(request, result, startTime, begin, null);
            return success(result);
        }
        catch (Exception e)
        {
            log.error("数据开发-手动映射执行失败 source={}, target={}",
                    request.getSourceName(), request.getTargetSourceName(), e);
            String failure = e instanceof ServiceException && StringUtils.isNotEmpty(e.getMessage())
                    ? e.getMessage() : "数据映射执行失败，请联系管理员";
            writeManualMappingLog(request, null, startTime, begin, failure);
            return error(failure);
        }
    }

    /**
     * 手动映射落一行 dispatch_run_log。
     *
     * <p>试跑只出计划、不写数据，因此不留痕；真实执行无论成败都留一行，
     * mapping_id 用虚拟值（这个入口不挂调度单），让运行日志页能按归属把它和调度批次分开筛。</p>
     */
    private void writeManualMappingLog(DataMappingRequest request, Map<String, Object> result,
                                       Date startTime, long begin, String failure)
    {
        if (request.isDryRun())
        {
            return;
        }
        try
        {
            int successCount = intOf(result, "successCount");
            int failCount = intOf(result, "failCount");
            DispatchLog row = new DispatchLog();
            row.setId(IdWorker.getId());
            row.setDispatchId(IDispatchLogService.VIRTUAL_MAPPING_MANUAL);
            row.setDispatchName("数据开发-手动映射（一次性，不挂调度单）");
            row.setSourceName(request.getSourceName());
            row.setTargetName(request.getTargetSourceName());
            row.setTargetTable(request.getTargetTable());
            row.setOperationType(StringUtils.isEmpty(request.getOperationType()) ? "INSERT" : request.getOperationType());
            row.setRowsRead(intOf(result, "rowsRead"));
            row.setSuccessCount(successCount);
            row.setFailCount(failCount);
            row.setTotalCount(successCount + failCount);
            row.setBatchCount(intOf(result, "batchCount"));
            row.setTriggerSource("MANUAL");
            row.setSyncMode(request.getSyncMode());
            row.setWrittenCount(successCount);
            row.setWmTo(strOf(result, "wmTo"));
            boolean partial = failure == null && failCount > 0;
            row.setStatus(failure == null && failCount == 0 ? "0" : "1");
            row.setPhase(failure == null ? (partial ? "PARTIAL" : "DONE") : "FAILED");
            row.setErrorMsg(failure != null ? failure
                    : (partial ? firstError(result) : null));
            row.setExecuteTime(System.currentTimeMillis() - begin);
            row.setStartTime(startTime);
            row.setEndTime(new Date());
            row.setRemark("手动一次性映射（源库 " + request.getSourceDatabase() + " → 目标库 "
                    + request.getTargetDatabase() + "）");
            row.setCreateBy(SecurityUtils.getUsername());
            runLogService.insertDispatchLog(row);
        }
        catch (Exception ex)
        {
            // 留痕失败不能反过来盖掉业务结果：这一行落不进只在服务端留一条 warn
            log.warn("[手动映射] 运行日志落库失败: {}", ex.getMessage());
        }
    }

    private static int intOf(Map<String, Object> result, String key)
    {
        Object v = result == null ? null : result.get(key);
        return v instanceof Number ? ((Number) v).intValue() : 0;
    }

    private static String strOf(Map<String, Object> result, String key)
    {
        Object v = result == null ? null : result.get(key);
        return v == null ? null : String.valueOf(v);
    }

    /** 部分行失败时把首条错误样本带上，明细仍在 sys_oper_log 的返回值里 */
    private static String firstError(Map<String, Object> result)
    {
        Object errors = result == null ? null : result.get("errors");
        if (errors instanceof List && !((List<?>) errors).isEmpty())
        {
            Object first = ((List<?>) errors).get(0);
            return first == null ? null : StringUtils.substring(String.valueOf(first), 0, 1000);
        }
        return strOf(result, "message");
    }
}
