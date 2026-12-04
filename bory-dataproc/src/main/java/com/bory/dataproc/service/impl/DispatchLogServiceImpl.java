package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.DispatchRunError;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.mapper.DispatchRunErrorMapper;
import com.bory.dataproc.mapper.DispatchLogMapper;
import com.bory.dataproc.service.IDispatchLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 数据映射执行日志Service业务层处理
 *
 * @author bory
 */
@Service
public class DispatchLogServiceImpl implements IDispatchLogService
{
    private static final Logger log = LoggerFactory.getLogger(DispatchLogServiceImpl.class);

    @Autowired
    private DispatchLogMapper sysDataMappingLogMapper;

    @Autowired
    private DispatchRunErrorMapper diRunErrorMapper;

    @Override
    public List<DispatchLog> selectDispatchLogList(DispatchLog log)
    {
        return sysDataMappingLogMapper.selectList(buildQueryWrapper(log));
    }

    @Override
    public List<DispatchLog> selectDispatchLogByMappingId(Long mappingId)
    {
        return sysDataMappingLogMapper.selectList(
                new LambdaQueryWrapper<DispatchLog>()
                        .eq(DispatchLog::getDispatchId, mappingId)
                        .orderByDesc(DispatchLog::getGmtCreate));
    }

    @Override
    public int insertDispatchLog(DispatchLog log)
    {
        // dat_run_log 有 15 个 NOT NULL 无默认值列，漏一个就是 ERROR 1364，而两个调用方都把
        // 落库失败 catch 成 warn（DispatchSqlExecutorController 的「留痕失败不能盖掉业务结果」分支），
        // 结果是「日志没落进去」这件事本身不留痕。语义值由调用方给，这里只兜三列本轮没有来源的：
        //   skipped_count   转换跳过数：调用方按引擎回传的 skippedCount 给值，没给(历史链路)记 0
        //   is_wm_advanced  失败/未推进批次一律 0，宁保守不虚报水位
        //   reconcile_status 对账任务下一轮才有，先 PENDING
        //   written_count   只有手动映射那趟能当场给出行数，调度那趟落库时还在 PREPARING
        //   config_version  手动映射不挂调度单，没有版本可快照，记 0
        if (log.getConfigVersion() == null)
        {
            log.setConfigVersion(0);
        }
        if (log.getWrittenCount() == null)
        {
            log.setWrittenCount(log.getSuccessCount() == null ? 0 : log.getSuccessCount());
        }
        if (log.getSkippedCount() == null)
        {
            log.setSkippedCount(0);
        }
        if (log.getIsWmAdvanced() == null)
        {
            log.setIsWmAdvanced("0");
        }
        if (log.getReconcileStatus() == null)
        {
            log.setReconcileStatus("PENDING");
        }
        return sysDataMappingLogMapper.insert(log);
    }

    @Override
    public int updateDispatchLog(DispatchLog log)
    {
        if (log == null || log.getId() == null)
        {
            return 0;
        }
        // 只回写本次传入的非空字段(MyBatis-Plus 默认 NOT_NULL 策略)，避免覆盖其他列。
        //
        // start_time 是 dat_run_log 的分片键（ShardingRuleFactory:67），ShardingSphere 不允许它出现在 SET 里：
        // 带上就整条 UPDATE 被拒 —— java.sql.SQLException: Can not update sharding value for table 'dat_run_log'。
        // 而 doExecute 的终态回写传的是插入时就带着 startTime 的整只 execLog，所以批次跑完了日志仍停在
        // 「运行中」（/tmp/borys_run8081.log 里 12:38:58 起 66 次「保存执行日志失败」即此）。
        // 中途的进度回写 flushProgress 用的是只带计数字段的 patch，不含 startTime，所以它一直是好的——
        // 症状因此是「有进度、无终态」。这里把分片键摘出 SET 再回写，结束后还原，调用方拿到的实体语义不变；
        // start_time 建批次时就已落库、运行期不改，不需要回写。
        Date shardingKey = log.getStartTime();
        if (shardingKey == null)
        {
            return sysDataMappingLogMapper.updateById(log);
        }
        log.setStartTime(null);
        try
        {
            return sysDataMappingLogMapper.updateById(log);
        }
        finally
        {
            log.setStartTime(shardingKey);
        }
    }

    @Override
    public int insertRunErrors(Long runLogId, List<DataMappingRequest.RowError> rowErrors)
    {
        if (runLogId == null || rowErrors == null || rowErrors.isEmpty())
        {
            return 0;
        }
        int n = 0;
        for (DataMappingRequest.RowError e : rowErrors)
        {
            try
            {
                DispatchRunError row = new DispatchRunError();
                row.setRunLogId(runLogId);
                // 三列 NOT NULL：缺值就补占位，别因留痕文本超界把整行丢掉
                row.setRowKey(cut(emptyTo(e.rowKey, "-"), 255));
                row.setErrorType(cut(emptyTo(e.errorType, DispatchRunError.TYPE_LOOKUP_MISS), 20));
                row.setErrorMsg(cut(emptyTo(e.errorMsg, "未给出原因"), 1000));
                row.setRowSnapshot(jsonOrEmpty(e.rowSnapshot));
                row.setGmtCreate(DateUtils.getNowDate());
                diRunErrorMapper.insert(row);
                n++;
            }
            catch (Exception ex)
            {
                // 留痕失败不能盖掉同步结果：批次日志已经落好了，这里降级成一条 warn
                log.warn("落 dat_run_error 失败(run_log_id={}, row_key={}): {}", runLogId, e.rowKey, ex.getMessage());
            }
        }
        return n;
    }

    private static String emptyTo(String v, String dft)
    {
        return StringUtils.isEmpty(v) ? dft : v;
    }

    private static String cut(String v, int max)
    {
        if (v == null)
        {
            return null;
        }
        return v.length() <= max ? v : v.substring(0, max);
    }

    /** row_snapshot 是 JSON 列，喂进去的必须是 JSON 对象，否则整条 insert 被 3140 打回 */
    private static String jsonOrEmpty(String v)
    {
        if (StringUtils.isEmpty(v))
        {
            return null;
        }
        String t = v.trim();
        return (t.startsWith("{") || t.startsWith("[")) ? t : null;
    }

    @Override
    public DispatchLog selectDispatchLogById(Long id)
    {
        return id == null ? null : sysDataMappingLogMapper.selectById(id);
    }

    @Override
    public int purgeDispatchLogs(int keepDays)
    {
        if (keepDays <= 0)
        {
            return 0;
        }
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -keepDays);
        // 运行中的批次不动，避免清理时误删正在推进的日志
        int deleted = sysDataMappingLogMapper.delete(
                new LambdaQueryWrapper<DispatchLog>()
                        .lt(DispatchLog::getGmtCreate, c.getTime())
                        .ne(DispatchLog::getStatus, "2"));
        if (deleted > 0)
        {
            log.info("运行日志保留策略: 清理 {} 天前的 dat_run_log {} 条", keepDays, deleted);
        }
        return deleted;
    }

    @Override
    public int failStaleRunningLogs(Date olderThan)
    {
        if (olderThan == null)
        {
            return 0;
        }
        DispatchLog patch = new DispatchLog();
        patch.setStatus("1");
        patch.setPhase("FAILED");
        patch.setEndTime(DateUtils.getNowDate());
        patch.setErrorMsg("执行进程中断(服务重启或超时)，未记录结束状态");
        int fixed = sysDataMappingLogMapper.update(patch,
                new LambdaQueryWrapper<DispatchLog>()
                        .eq(DispatchLog::getStatus, "2")
                        .lt(DispatchLog::getStartTime, olderThan));
        if (fixed > 0)
        {
            log.info("运行日志收敛: {} 条停留在\"运行中\"的中断批次已标记为失败", fixed);
        }
        return fixed;
    }

    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<DispatchLog> buildQueryWrapper(DispatchLog log)
    {
        LambdaQueryWrapper<DispatchLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(log.getDispatchId() != null, DispatchLog::getDispatchId, log.getDispatchId());
        wrapper.like(StringUtils.isNotEmpty(log.getDispatchName()), DispatchLog::getDispatchName, log.getDispatchName());
        wrapper.eq(StringUtils.isNotEmpty(log.getStatus()), DispatchLog::getStatus, log.getStatus());

        // 日期范围查询：键名用 addDateRange 的默认 beginTime/endTime，兼容字符串与 Date。
        // 过滤列取 start_time 而不是 create_time —— start_time 是 dat_run_log 的分片键，
        // 按它筛才能让 ShardingSphere 裁掉区间外的月表，否则每次查询都要扫遍 12 张月表。
        Map<String, Object> params = log.getParams();
        if (params != null)
        {
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null && end != null)
            {
                wrapper.between(DispatchLog::getStartTime, begin, end);
            }
        }

        wrapper.orderByDesc(DispatchLog::getGmtCreate);
        return wrapper;
    }

    /** 安全地把 params 中的日期值(字符串或 Date)解析为 Date，解析失败返回 null */
    private static Date toDateSafely(Object v)
    {
        if (v == null)
        {
            return null;
        }
        if (v instanceof Date)
        {
            return (Date) v;
        }
        return DateUtils.parseDate(v);
    }
}
