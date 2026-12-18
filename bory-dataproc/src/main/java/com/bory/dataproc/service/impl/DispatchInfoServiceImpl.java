package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.core.domain.entity.User;
import com.bory.common.utils.DistributedLockUtils;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.IUserService;
import com.bory.dataproc.config.DispatchSyncSettings;
import com.bory.dataproc.domain.DispatchLog;
import com.bory.dataproc.domain.DispatchRunError;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchFunction;
import com.bory.dataproc.domain.DispatchSqlView;
import com.bory.dataproc.event.DispatchScheduleEvent;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.domain.dto.DispatchRunProgress;
import com.bory.dataproc.domain.dto.MappingProgressInfo;
import com.bory.dataproc.domain.dto.FieldRuleDTO;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;
import com.bory.dataproc.domain.dto.TransformRequest;
import com.bory.dataproc.domain.dto.TransformResult;
import com.bory.dataproc.mapper.DispatchInfoMapper;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.service.IDispatchLogService;
import com.bory.dataproc.service.IDispatchInfoService;
import com.bory.dataproc.service.IDispatchFunctionService;
import com.bory.dataproc.service.IDispatchSqlViewService;
import com.bory.dataproc.support.OrgSyncTargets;
import com.bory.dataproc.support.TargetLookupResolver;
import tools.jackson.core.type.TypeReference;
import java.text.ParsePosition;
import java.time.Duration;
import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 字段映射配置Service业务层处理
 *
 * @author bory
 */
@Service("sysFieldMappingService")
public class DispatchInfoServiceImpl implements IDispatchInfoService
{
    private static final Logger log = LoggerFactory.getLogger(DispatchInfoServiceImpl.class);

    @Autowired
    private DispatchInfoMapper sysFieldMappingMapper;

    /** 传输申请单号由编码中心发号：规则 DATA_DISPATCH 的种子见 sql/review/03_dataproc_code_rule_seed.sql */
    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private IDispatchSqlExecutorService sqlExecutorService;

    @Autowired
    private IDispatchLogService sysDataMappingLogService;

    /** 调度注册由 quartz 侧监听事件完成，dataproc 不反向依赖 quartz */
    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private IDispatchSqlViewService diSqlViewService;

    @Autowired
    private IDispatchFunctionService diFieldFunctionService;

    /** 数据集成全局参数(sys_config)；未装配时退回内置默认值 */
    @Autowired(required = false)
    private DispatchSyncSettings settings;

    /** 按用户名反查操作人ID（调度/异步线程无登录态时，组织域受控写入仍需记录操作人） */
    @Autowired(required = false)
    private IUserService sysUserService;

    /** 异步同步默认并发线程数(sys_config 不可用时) */
    private static final int DEFAULT_SYNC_THREADS = 4;

    /** 传输申请单号规则标识（sys_code_rule.rule_code） */
    private static final String RULE_DATA_DISPATCH = "DATA_DISPATCH";

    /** 异步同步等待队列长度 */
    private static final int DI_QUEUE_CAPACITY = 200;

    /** 已结束批次在内存中保留的时长，供前端读取终态 */
    private static final long PROGRESS_RETAIN_MS = 10 * 60 * 1000L;

    /** 进度回写日志表的限流间隔 */
    private static final long PROGRESS_FLUSH_MS = 2000L;

    /** 日志保留维护最多每 6 小时执行一次 */
    private static final long MAINTAIN_INTERVAL_MS = 6 * 60 * 60 * 1000L;

    /** 超过该时长仍处于"运行中"的批次视为已中断(服务重启/进程被杀) */
    private static final int STALE_RUNNING_HOURS = 6;

    /** 运行日志默认保留天数 */
    private static final int DEFAULT_KEEP_DAYS = 90;

    /** 水位值的最大存储宽度：与 dispatch_info.wm_init/wm_current、dispatch_run_log.wm_from/wm_to 的 varchar(255) 一致 */
    private static final int WM_VALUE_MAX_LEN = 255;

    /** 正在执行/刚结束的批次(runId -> 进度) */
    private final Map<Long, DispatchRunProgress> runs = new ConcurrentHashMap<>();

    private volatile ThreadPoolExecutor diExecutorRef;

    private final AtomicLong diThreadSeq = new AtomicLong(0L);

    private final AtomicLong lastMaintainAt = new AtomicLong(0L);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public DispatchInfo selectDispatchInfoById(Long id)
    {
        return sysFieldMappingMapper.selectById(id);
    }

    @Override
    public List<DispatchInfo> selectDispatchInfoList(DispatchInfo sysFieldMapping)
    {
        return sysFieldMappingMapper.selectList(buildQueryWrapper(sysFieldMapping));
    }

    @Override
    public int insertDispatchInfo(DispatchInfo sysFieldMapping)
    {
        if (StringUtils.isEmpty(sysFieldMapping.getApplicant()))
        {
            try
            {
                sysFieldMapping.setApplicant(SecurityUtils.getUsername());
            }
            catch (Exception ignore)
            {
                // 非 Web 线程无上下文：申请人允许为空
                log.warn("获取当前登录用户名失败，申请人留空", ignore);
            }
        }
        // 申请单号统一由编码中心发号：前端带上来的号一律不作数，
        // 否则两条路各发各的号，撞了只会报唯一键冲突
        sysFieldMapping.setCode(businessCodeService.generate(RULE_DATA_DISPATCH));
        applyKeyFromPrimaryRule(sysFieldMapping);
        validateUpdateKey(sysFieldMapping);
        validateRuleSourceColumns(sysFieldMapping);
        validateSyncStrategy(sysFieldMapping);
        // dat_dispatch 这些列全是 NOT NULL 且库上没有默认值，前端表单漏传哪一列，
        // 保存就当场 ERROR 1364，而报错只会以「保存失败」的面目出现在页面上。
        // 缺省一律取「不擅自启动任何东西」的那一档，和向导的初始表单保持一致：
        // status 1=暂停（0 会让 DispatchScheduleListener 直接挂上定时任务，启用必须由人点）、
        // sync_mode FULL（validateSyncStrategy 也是把空值当全量算；配成 INCR 会存下
        // 一条没有增量标记列、每次执行都报错的调度）。
        if (StringUtils.isEmpty(sysFieldMapping.getStatus()))
        {
            sysFieldMapping.setStatus("1");
        }
        if (StringUtils.isEmpty(sysFieldMapping.getSyncMode()))
        {
            sysFieldMapping.setSyncMode("FULL");
        }
        if (sysFieldMapping.getBatchSize() == null)
        {
            sysFieldMapping.setBatchSize(2000);
        }
        if (sysFieldMapping.getMaxRowsPerRun() == null)
        {
            sysFieldMapping.setMaxRowsPerRun(0);
        }
        if (sysFieldMapping.getWmSafeLagSec() == null)
        {
            sysFieldMapping.setWmSafeLagSec(0);
        }
        // 目标表缺列时默认「报错」而不是自动 ALTER，补列必须由人显式打开
        if (StringUtils.isEmpty(sysFieldMapping.getAutoAddColumn()))
        {
            sysFieldMapping.setAutoAddColumn("0");
        }
        // config_version 首版固定 1；真正的「保存即 +1 并追加 dat_dispatch_version」
        // 要等版本快照服务（下一轮）
        if (sysFieldMapping.getConfigVersion() == null)
        {
            sysFieldMapping.setConfigVersion(1);
        }
        int rows = sysFieldMappingMapper.insert(sysFieldMapping);
        publishScheduleUpsert(sysFieldMapping);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDispatchInfo(DispatchInfo sysFieldMapping)
    {
        // 调度单号是规则 dat_dispatch.code 管的号面：编辑不许改号，置 null 让 MyBatis-Plus 不更新这一列
        sysFieldMapping.setCode(null);
        // updateById 仅更新非空字段：校验用"旧记录+本次改动"合并后的生效配置
        DispatchInfo existing = sysFieldMapping.getId() == null ? null : sysFieldMappingMapper.selectById(sysFieldMapping.getId());
        if (existing != null)
        {
            DispatchInfo effective = new DispatchInfo();
            effective.setTargetSourceName(firstNonEmpty(sysFieldMapping.getTargetSourceName(), existing.getTargetSourceName()));
            effective.setTargetDatabase(firstNonEmpty(sysFieldMapping.getTargetDatabase(), existing.getTargetDatabase()));
            effective.setTargetTable(firstNonEmpty(sysFieldMapping.getTargetTable(), existing.getTargetTable()));
            effective.setOperationType(firstNonEmpty(sysFieldMapping.getOperationType(), existing.getOperationType()));
            effective.setUpdateKey(sysFieldMapping.getUpdateKey() != null ? sysFieldMapping.getUpdateKey() : existing.getUpdateKey());
            effective.setSourceOutKey(sysFieldMapping.getSourceOutKey() != null ? sysFieldMapping.getSourceOutKey() : existing.getSourceOutKey());
            effective.setFieldRules(sysFieldMapping.getFieldRules() != null ? sysFieldMapping.getFieldRules() : existing.getFieldRules());
            // 源端信息（核对源字段存在性要用；updateById 只写非空列，同样按生效值取）
            effective.setSourceType(firstNonEmpty(sysFieldMapping.getSourceType(), existing.getSourceType()));
            effective.setSourceName(firstNonEmpty(sysFieldMapping.getSourceName(), existing.getSourceName()));
            effective.setSourceDatabase(firstNonEmpty(sysFieldMapping.getSourceDatabase(), existing.getSourceDatabase()));
            effective.setSourceTable(firstNonEmpty(sysFieldMapping.getSourceTable(), existing.getSourceTable()));
            effective.setSourceViewId(sysFieldMapping.getSourceViewId() != null ? sysFieldMapping.getSourceViewId() : existing.getSourceViewId());
            // 判重键只有「主键勾选」一个入口：先按生效配置补齐两端，再校验，最后把推导值写回待更新记录
            applyKeyFromPrimaryRule(effective);
            if (StringUtils.isEmpty(sysFieldMapping.getUpdateKey()))
            {
                sysFieldMapping.setUpdateKey(effective.getUpdateKey());
            }
            if (StringUtils.isEmpty(sysFieldMapping.getSourceOutKey()))
            {
                sysFieldMapping.setSourceOutKey(effective.getSourceOutKey());
            }
            validateUpdateKey(effective);
            validateRuleSourceColumns(effective);
            // 同步策略：updateById 只写非空列，同样按"旧记录+本次改动"合并后校验
            DispatchInfo effStrategy = mergeStrategyForValidate(sysFieldMapping, existing);
            validateSyncStrategy(effStrategy);
        }
        // 增量口径变了(标记列/方式/取数条件/源定义)时，旧水位不再属于新口径：
        // 沿用轻则执行期解析失败，重则静默按错误位置过滤而跳数，所以保存时一并清空
        boolean wmBasisDirty = existing != null && wmBasisChanged(sysFieldMapping, existing);
        // 同上：编辑一次 +1，让运行日志里的 config_version 快照有可比的口径
        if (existing != null)
        {
            Integer prev = existing.getConfigVersion();
            sysFieldMapping.setConfigVersion(prev == null ? 1 : prev + 1);
        }
        int rows = sysFieldMappingMapper.updateById(sysFieldMapping);
        if (wmBasisDirty)
        {
            // updateById 只写非空列，清空水位必须走显式 SET NULL
            LambdaUpdateWrapper<DispatchInfo> clear = new LambdaUpdateWrapper<>();
            clear.eq(DispatchInfo::getId, sysFieldMapping.getId()).set(DispatchInfo::getWmCurrent, null);
            sysFieldMappingMapper.update(null, clear);
            log.info("[同步策略] 调度 {} 的增量口径已变更，已清空上次同步位置（下次增量从起始位置/整表重搬）",
                    sysFieldMapping.getId());
        }
        // 重读完整记录再通知 Quartz：updateById 只写非空列，用补丁对象判断 cron/status 会失真
        DispatchInfo full = sysFieldMapping.getId() == null ? null : sysFieldMappingMapper.selectById(sysFieldMapping.getId());
        publishScheduleUpsert(full != null ? full : sysFieldMapping);
        return rows;
    }

    /** 合并"本次改动 + 旧记录"得到生效中的同步策略，仅用于校验(不落库) */
    private DispatchInfo mergeStrategyForValidate(DispatchInfo patch, DispatchInfo existing)
    {
        DispatchInfo e = new DispatchInfo();
        e.setOperationType(patch.getOperationType() != null ? patch.getOperationType() : existing.getOperationType());
        e.setSyncMode(patch.getSyncMode() != null ? patch.getSyncMode() : existing.getSyncMode());
        e.setWmColumn(patch.getWmColumn() != null ? patch.getWmColumn() : existing.getWmColumn());
        e.setWmDataType(patch.getWmDataType() != null ? patch.getWmDataType() : existing.getWmDataType());
        e.setWmInit(patch.getWmInit() != null ? patch.getWmInit() : existing.getWmInit());
        e.setWmSafeLagSec(patch.getWmSafeLagSec() != null ? patch.getWmSafeLagSec() : existing.getWmSafeLagSec());
        e.setBatchSize(patch.getBatchSize() != null ? patch.getBatchSize() : existing.getBatchSize());
        e.setMaxRowsPerRun(patch.getMaxRowsPerRun() != null ? patch.getMaxRowsPerRun() : existing.getMaxRowsPerRun());
        e.setFilterExpr(patch.getFilterExpr() != null ? patch.getFilterExpr() : existing.getFilterExpr());
        // 源端信息用于核对水位列是否真的存在
        e.setSourceType(existing.getSourceType());
        e.setSourceName(existing.getSourceName());
        e.setSourceDatabase(existing.getSourceDatabase());
        e.setSourceTable(existing.getSourceTable());
        e.setSourceViewId(existing.getSourceViewId());
        return e;
    }

    /**
     * 保存时校验同步策略。增量最容易配错的地方是"选了个会回改的列当水位"和"水位列根本不存在"，
     * 这两种都只会在跑了几万行、甚至跑完之后的下一次才发现漏数据，所以在这里一次性拦住。
     */
    private void validateSyncStrategy(DispatchInfo mapping)
    {
        // 取数条件在保存时就校验形状，坏条件不该等到跑几万行才从错误日志里露出来
        sqlExecutorService.validateFilterExpr(mapping.getFilterExpr());

        String mode = StringUtils.isEmpty(mapping.getSyncMode()) ? "FULL" : mapping.getSyncMode().trim().toUpperCase();
        if (!"FULL".equals(mode) && !"INCR".equals(mode))
        {
            throw new ServiceException("同步模式只支持 FULL(全量) 或 INCR(增量)，当前为 " + mapping.getSyncMode());
        }
        mapping.setSyncMode(mode);
        if (mapping.getBatchSize() != null && (mapping.getBatchSize() < 100 || mapping.getBatchSize() > 50000))
        {
            throw new ServiceException("单批行数应在 100~50000 之间，当前 " + mapping.getBatchSize());
        }
        if (mapping.getMaxRowsPerRun() != null && mapping.getMaxRowsPerRun() < 0)
        {
            throw new ServiceException("单次执行行数上限不能为负数(0 表示不限)");
        }
        if (mapping.getWmSafeLagSec() != null && (mapping.getWmSafeLagSec() < 0 || mapping.getWmSafeLagSec() > 86400))
        {
            throw new ServiceException("安全回看秒数应在 0~86400 之间");
        }
        if (!"INCR".equals(mode))
        {
            return;
        }
        String op = StringUtils.isEmpty(mapping.getOperationType()) ? "INSERT" : mapping.getOperationType().trim().toUpperCase();
        if ("INSERT".equals(op))
        {
            // INSERT 不判重：失败/取消后重跑、安全余量回看都会把同一行再插一次，只能靠 UPSERT 获得幂等
            log.warn("[同步策略] 调度 {} 是 INSERT + 增量：INSERT 不判重，重跑或回看边界时会重复插入，建议改用 UPSERT", mapping.getId());
        }
        if (StringUtils.isEmpty(mapping.getWmColumn()))
        {
            throw new ServiceException("增量同步需要选择增量标记列：按日期选源端的时间列，按递增编号选自增 id/序列号这类数值列");
        }
        String wmCol = mapping.getWmColumn().trim();
        if (!wmCol.matches("[A-Za-z_][A-Za-z0-9_]{0,63}"))
        {
            throw new ServiceException("增量标记列名不合法: " + wmCol);
        }
        mapping.setWmColumn(wmCol);
        String kind = StringUtils.isEmpty(mapping.getWmDataType()) ? "AUTO" : mapping.getWmDataType().trim().toUpperCase();
        if (!"AUTO".equals(kind) && !"TIME".equals(kind) && !"NUMBER".equals(kind) && !"TEXT".equals(kind))
        {
            throw new ServiceException("增量方式只支持 按日期(TIME) / 按递增编号(NUMBER) / 自动判定(AUTO)，当前为 " + mapping.getWmDataType());
        }
        // 安全余量只对时间列成立：递增编号按 >= 回看会把"上一个编号"那一行再处理一遍
        if ("NUMBER".equals(kind) || "TEXT".equals(kind))
        {
            mapping.setWmSafeLagSec(0);
        }
        validateWmInit(kind, mapping);
        // 物理表源可以当场核对列存在性并按真实类型修正 AUTO；SQL 视图源只能等执行时暴露
        if (StringUtils.isNotEmpty(mapping.getSourceTable())
                && !"SQLDEV".equals(normalizeSourceType(mapping.getSourceType())))
        {
            List<Map<String, Object>> cols = sqlExecutorService.listTableColumns(
                    mapping.getSourceName(), mapping.getSourceDatabase(), mapping.getSourceTable());
            if (cols == null || cols.isEmpty())
            {
                log.warn("[同步策略] 源表 {} 列信息不可用，跳过增量标记列校验", mapping.getSourceTable());
                return;
            }
            for (Map<String, Object> c : cols)
            {
                Object name = c.get("column_name");
                if (name == null || !String.valueOf(name).equalsIgnoreCase(wmCol))
                {
                    continue;
                }
                String realKind = kindOfDataType(StringUtils.lowerCase(String.valueOf(c.get("data_type"))));
                if (!"TIME".equals(realKind))
                {
                    // 数值/文本列没有"秒"的概念，安全余量在这里一律归零
                    mapping.setWmSafeLagSec(0);
                }
                if ("AUTO".equals(kind))
                {
                    mapping.setWmDataType(realKind);
                    // AUTO 解析出真实类型后，起始位置要按真实类型再校验一次：非法起点不该等到执行才暴露
                    validateWmInit(realKind, mapping);
                }
                else if (!realKind.equals(kind) && !"TEXT".equals(realKind))
                {
                    throw new ServiceException("增量标记列 " + wmCol + " 在源表的类型是 " + c.get("data_type")
                            + ("TIME".equals(kind) ? "，不是时间类型：按日期增量只能选时间列"
                            : "NUMBER".equals(kind) ? "，不是数值类型：按递增编号增量只能选递增的数值列"
                            : "，与配置的 " + kind + " 不一致"));
                }
                warnWmColumnShape(mapping, op, realKind, c);
                return;
            }
            throw new ServiceException("源表 " + mapping.getSourceTable() + " 不存在增量标记列 " + wmCol);
        }
    }

    /**
     * 增量口径是否变了：标记列/方式/取数条件/源定义任一改动，旧水位都不再适用于新口径。
     * 只认请求里真的传了的字段(null=沿用旧值)；列名/枚举按忽略大小写比较。
     */
    private boolean wmBasisChanged(DispatchInfo patch, DispatchInfo existing)
    {
        return changedKey(patch.getWmColumn(), existing.getWmColumn())
                || changedKey(patch.getWmDataType(), existing.getWmDataType())
                || changedText(patch.getFilterExpr(), existing.getFilterExpr())
                || changedText(patch.getSourceType(), existing.getSourceType())
                || changedText(patch.getSourceName(), existing.getSourceName())
                || changedText(patch.getSourceTable(), existing.getSourceTable())
                || (patch.getSourceViewId() != null && !patch.getSourceViewId().equals(existing.getSourceViewId()));
    }

    /** 列名/枚举型字段：忽略大小写与首尾空白 */
    private boolean changedKey(String patch, String oldValue)
    {
        if (patch == null) return false;
        return !patch.trim().equalsIgnoreCase(oldValue == null ? "" : oldValue.trim());
    }

    /** 文本型字段(取数条件/源标识)：忽略首尾空白，其余原样比较 */
    private boolean changedText(String patch, String oldValue)
    {
        if (patch == null) return false;
        return !patch.trim().equals(oldValue == null ? "" : oldValue.trim());
    }

    /**
     * 保存期只告警不拦截的两类水位口径隐患：它们不会让某一批失败，
     * 只会以"重复行"或"漏行"的形式在后续批次里出现，先在日志里留一条可查的线索。
     */
    private void warnWmColumnShape(DispatchInfo mapping, String op, String realKind, Map<String, Object> col)
    {
        if ("INSERT".equals(op) && "TIME".equals(realKind)
                && mapping.getWmSafeLagSec() != null && mapping.getWmSafeLagSec() > 0)
        {
            log.warn("[同步策略] 调度 {} 是 INSERT + 按日期 + 安全余量 {}s：回看窗口内的行每轮都会再插入一次，建议改用 UPSERT 或把余量设为 0",
                    mapping.getId(), mapping.getWmSafeLagSec());
        }
        if ("NUMBER".equals(realKind))
        {
            Object ck = col.get("column_key");
            String k = ck == null ? "" : String.valueOf(ck).toUpperCase();
            if (!"PRI".equals(k) && !"UNI".equals(k))
            {
                log.warn("[同步策略] 调度 {} 的增量标记列 {} 不是主键/唯一索引：同一编号有多行时，单次上限截断或并发写入会漏读，建议换唯一递增列",
                        mapping.getId(), mapping.getWmColumn());
            }
        }
    }

    /**
     * 起始位置按「增量方式」校验：按日期要能解析成时间，按递增编号要能解析成数字。
     * AUTO 场景在源表真实类型解析出来后再调一次，避免非法起点拖到执行期才报。
     */
    private void validateWmInit(String kind, DispatchInfo mapping)
    {
        String init = mapping.getWmInit();
        if (StringUtils.isEmpty(init))
        {
            // 空白起点按"未设置"落库：执行侧本来也会 trim 成空，存一串空格只会在界面上看起来像配了值
            if (init != null) mapping.setWmInit(null);
            return;
        }
        String v = init.trim();
        // 超宽的水位值落库时在严格模式下会报 Data too long(此时数据已写入、位置不动，下轮重复搬)，
        // 非严格模式下会被截断，边界行每轮重复读取，所以在保存期就按列宽拦住
        if (v.length() > WM_VALUE_MAX_LEN)
        {
            throw new ServiceException("起始位置过长(" + v.length() + " 字符)，水位值最多保存 "
                    + WM_VALUE_MAX_LEN + " 字符；文本列请改用较短的唯一值或在源端生成短编码");
        }
        if ("TIME".equals(kind) && !isWmTime(v))
        {
            throw new ServiceException("按日期增量的起始位置不是时间格式: " + v + "(建议 yyyy-MM-dd HH:mm:ss，可带毫秒如 .123)");
        }
        if ("NUMBER".equals(kind) && !v.matches("-?\\d+(\\.\\d+)?"))
        {
            throw new ServiceException("按递增编号增量的起始位置不是数字: " + v);
        }
        mapping.setWmInit(v);
    }

    /** 水位起点是否可按时间解析(与执行侧 parseWmTimestamp 支持的格式保持一致，含可选小数秒) */
    private boolean isWmTime(String v)
    {
        // 小数秒不属于 SimpleDateFormat 的字段：先截掉再按历史 7 种格式解析，与执行侧同一口径
        String s = v == null ? "" : v.replace('T', ' ').trim();
        int dot = s.indexOf('.');
        if (dot > 0 && s.substring(0, dot).indexOf(':') > 0 && s.substring(dot + 1).matches("\\d{1,9}"))
        {
            s = s.substring(0, dot);
        }
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd",
                "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd", "yyyyMMddHHmmss", "yyyyMMdd"};
        for (String pt : patterns)
        {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(pt);
            sdf.setLenient(false);
            // 整串消费：只要前缀能配上就放行会把 "2026-11-28 25:00:00" 存进去，执行侧再报解析失败
            ParsePosition pos = new ParsePosition(0);
            try
            {
                if (sdf.parse(s, pos) != null && pos.getIndex() == s.length())
                {
                    return true;
                }
            }
            catch (Exception ignore)
            {
                // 换下一个格式
            }
        }
        return false;
    }

    /**
     * 保存时校验判重键：UPDATE/UPSERT 的 update_key 必须存在于目标表，否则写入只能靠自动建列、
     * 已有行永远匹配不上——这类配置错误过去要到执行后才暴露。目标源不可连通（如 ERP 离线）时
     * 跳过校验只记日志，避免离线阻塞配置保存。
     */
    private void validateUpdateKey(DispatchInfo mapping)
    {
        String op = mapping.getOperationType() == null ? "" : mapping.getOperationType().toUpperCase();
        if (!"UPDATE".equals(op) && !"UPSERT".equals(op)) return;
        String updateKey = mapping.getUpdateKey();
        if (StringUtils.isEmpty(updateKey)) return;
        try
        {
            List<Map<String, Object>> cols = sqlExecutorService.listTableColumns(
                    mapping.getTargetSourceName(), mapping.getTargetDatabase(), mapping.getTargetTable());
            if (cols == null || cols.isEmpty())
            {
                throw new ServiceException("目标表不存在或无列信息: " + mapping.getTargetTable() + "，请先核对目标数据源与表名");
            }
            Set<String> colNames = new LinkedHashSet<>();
            for (Map<String, Object> c : cols)
            {
                Object name = c.get("column_name");
                if (name != null) colNames.add(String.valueOf(name).toLowerCase());
            }
            // update_key 可以是逗号分隔的复合键(如 bom_id,child_material_id)，逐列校验，
            // 报错时点名缺的那一列，与其它列名校验同一口径
            List<String> keys = DispatchSqlExecutorService.splitKeys(updateKey);
            for (String k : keys)
            {
                if (!colNames.contains(k.toLowerCase()))
                {
                    throw new ServiceException("目标表 " + mapping.getTargetTable() + " 不存在判重列 " + k
                            + "（写入将自动建列，但已有行无法被匹配，请先试跑确认）");
                }
            }
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            log.warn("跳过 update_key 校验（目标源不可连通）: dispatchId={}, targetTable={}",
                    mapping.getId(), mapping.getTargetTable(), e);
        }
    }

    private String firstNonEmpty(String a, String b)
    {
        return StringUtils.isNotEmpty(a) ? a : b;
    }

    /**
     * 保存/试跑时核对「字段映射与函数」里的源字段是否真的存在于取数结果。
     *
     * <p>运行期取值是 sourceRow.get(sourceField)，列名写错不会报错、只会静默拿到 null——
     * 于是目标列被写成空值，日志还显示"成功"。物料/BOM 迁移最容易踩的就是这一条
     * （ERP 列名大小写、改名列、视图没 SELECT 出来的列），所以在这里提前点名。</p>
     *
     * <p>源不可连通或列信息拿不到时跳过校验只记日志，不阻断离线配置。</p>
     */
    private void validateRuleSourceColumns(DispatchInfo mapping)
    {
        // 目标列形状先查：不需要连源库，配错就当场拦下
        validateRuleTargetColumns(mapping);
        validateTargetRequiredColumns(mapping);
        Set<String> available = sourceColumnNames(mapping);
        List<String> missing = missingRuleSourceColumns(mapping, available);
        if (!missing.isEmpty())
        {
            throw new ServiceException("「字段映射与函数」里这些源字段在取数结果中不存在: "
                    + String.join(", ", missing) + "（列名写错时该行会静默写入空值，请核对源表/视图的实际列名）");
        }
        warnUnmappedProjectedColumns(mapping, available);
        validateLookupRules(mapping, available);
    }

    /**
     * LOOKUP 规则保存期点名两类「运行期只会整批不命中」的配置：占位列在取数结果里取不到、反查表和反查列在目标库里不存在。
     *
     * <p>运行期是逐行反查，列名写错不会把批次弄红：每一行都未命中 ⇒ 这批一行不进目标表，
     * 而批次状态照常是「成功」——和「列名写错静默写空值」是同一类代价，所以留在这里当场拦。</p>
     *
     * <p>两侧元数据沿用同一口径：拿不到(连不上/判不了)只跳过这一项，既不当「没问题」、也不当「有问题」。</p>
     */
    private void validateLookupRules(DispatchInfo mapping, Set<String> available)
    {
        List<FieldRuleDTO> rules = parsedRules(mapping);
        if (rules == null || rules.isEmpty()) return;
        Map<Long, DispatchFunction> functions = loadFunctionMap();
        Map<String, Set<String>> colsCache = new HashMap<>();
        List<String> bad = new ArrayList<>();
        for (FieldRuleDTO r : rules)
        {
            if (!"FUNCTION".equalsIgnoreCase(r.getOperationType()) || r.getFunctionId() == null) continue;
            DispatchFunction f = functions.get(r.getFunctionId());
            if (f == null || !FUNC_LOOKUP.equalsIgnoreCase(f.getFuncType())) continue;
            String label = "字段「" + r.getTargetField() + "」用的函数「" + f.getName() + "」";
            TargetLookupResolver.Spec spec;
            try
            {
                spec = TargetLookupResolver.parse(f.getExpression());
            }
            catch (ServiceException e)
            {
                bad.add(label + " 的表达式不可用: " + e.getMessage());
                continue;
            }
            if (available != null)
            {
                for (String p : spec.placeholders)
                {
                    if (!available.contains(p.toLowerCase()))
                    {
                        bad.add(label + " 的占位列 {" + p + "} 在取数结果里没有(反查每行都不命中)");
                    }
                }
            }
            Set<String> targetCols = lookupTableColumns(mapping, spec.table, colsCache);
            if (targetCols == null)
            {
                continue;
            }
            if (targetCols.isEmpty())
            {
                bad.add(label + " 的反查表 " + spec.table + " 在目标库里不存在");
                continue;
            }
            for (String c : spec.keyColumns)
            {
                if (!targetCols.contains(lastIdentifier(c).toLowerCase()))
                {
                    bad.add(label + " 的条件列 " + c + " 在反查表 " + spec.table + " 上不存在");
                }
            }
            if (!targetCols.contains(lastIdentifier(spec.valueColumn).toLowerCase()))
            {
                bad.add(label + " 的取值列 " + spec.valueColumn + " 在反查表 " + spec.table + " 上不存在");
            }
        }
        if (!bad.isEmpty())
        {
            throw new ServiceException("「字段映射与函数」里这些 LOOKUP 反查配不上: " + String.join("; ", bad));
        }
    }

    /** 反查表在目标库上的列名集合；元数据判不了返回 null，表不存在返回空集 */
    private Set<String> lookupTableColumns(DispatchInfo mapping, String tableToken, Map<String, Set<String>> cache)
    {
        if (StringUtils.isEmpty(mapping.getTargetSourceName()) || StringUtils.isEmpty(tableToken)) return null;
        String table = lastIdentifier(tableToken);
        // 写「库.表」时按写的那个库取元数据，与运行期那条 SQL 在目标连接上的解析口径一致
        String database = tableToken.contains(".")
                ? tableToken.substring(0, tableToken.indexOf('.')) : mapping.getTargetDatabase();
        String ck = database + "." + table;
        if (cache.containsKey(ck)) return cache.get(ck);
        Set<String> cols = new HashSet<>();
        try
        {
            List<Map<String, Object>> infos = sqlExecutorService.listTableColumns(
                    mapping.getTargetSourceName(), database, table);
            if (infos == null)
            {
                log.warn("[字段映射] 反查表 {} 列信息不可用，跳过该项目标", tableToken);
                return null;
            }
            for (Map<String, Object> c : infos)
            {
                Object name = c.get("column_name");
                if (name != null) cols.add(String.valueOf(name).toLowerCase());
            }
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 反查表 {} 列信息不可用，跳过该项目标", tableToken, e);
            return null;
        }
        cache.put(ck, cols);
        return cols;
    }

    /** 取 库.模式.表 / 表.列 的最后一段：比对只用列名与表名本身 */
    private static String lastIdentifier(String token)
    {
        int dot = token.lastIndexOf('.');
        return dot < 0 ? token : token.substring(dot + 1);
    }

    /** 执行期只告警不中断：历史配置不应因为这次加的校验突然停跑，但空值风险要留在日志里 */
    private void warnRuleSourceColumns(DispatchInfo mapping)
    {
        Set<String> available = sourceColumnNames(mapping);
        List<String> missing = missingRuleSourceColumns(mapping, available);
        if (!missing.isEmpty())
        {
            log.warn("[字段映射] 调度 {} 的源字段在取数结果中不存在(这些目标列将被写入空值): {}",
                    mapping.getId(), String.join(", ", missing));
        }
        warnUnmappedProjectedColumns(mapping, available);
    }

    /**
     * 反方向——源端读得到、目标表也有同名列、但一条映射都不引用它：只记日志，不拦保存。
     *
     * <p>「故意不搬某一列」是合法配置(客户主档视图比目标表多好几列就是这么留的)，所以这条不能做成闸门；
     * 但静默丢整列的代价和列名写错一样，#248 的 vc_no 就是视图补出了列、映射没跟，
     * 日志显示同步成功、那一列一直空着。因此口径是「摊出来给人看」：保存/执行记日志，试跑直接回给前端。</p>
     */
    private void warnUnmappedProjectedColumns(DispatchInfo mapping, Set<String> available)
    {
        List<String> unmapped = unmappedProjectedColumns(mapping, available);
        if (!unmapped.isEmpty())
        {
            log.warn("[字段映射] 调度 {} 的取数结果里这些列目标表有同名列但没有映射指向(将保持库里现值/默认值，不会写入): {}",
                    mapping.getId(), String.join(", ", unmapped));
        }
    }

    /**
     * 取数结果里有、目标表上也有同名列、但「字段映射与函数」没引用到的列。
     *
     * <p>只认「目标表有同名列」的那部分：源端多投影一列而目标表根本没这列，本来就不可能写进去，
     * 报出来只会把真漏埋进噪声里(实测 16 条通道全按列名映射，噪声源就集中在这种对不上号的列)。</p>
     */
    private List<String> unmappedProjectedColumns(DispatchInfo mapping, Set<String> available)
    {
        List<String> out = new ArrayList<>();
        if (available == null || available.isEmpty() || StringUtils.isEmpty(mapping.getFieldRules())) return out;
        if (StringUtils.isEmpty(mapping.getTargetSourceName()) || StringUtils.isEmpty(mapping.getTargetTable())) return out;
        Set<String> used = referencedColumnTokens(mapping);
        List<Map<String, Object>> targetCols;
        try
        {
            targetCols = sqlExecutorService.listTableColumns(
                    mapping.getTargetSourceName(), mapping.getTargetDatabase(), mapping.getTargetTable());
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 调度 {} 目标表 {} 列信息不可用，跳过未映射列提示",
                    mapping.getId(), mapping.getTargetTable(), e);
            return out;
        }
        if (targetCols == null) return out;
        for (Map<String, Object> c : targetCols)
        {
            Object name = c.get("column_name");
            if (name == null) continue;
            String col = String.valueOf(name).toLowerCase();
            if (available.contains(col) && !used.contains(col)) out.add(col);
        }
        return out;
    }

    /** 解析「字段映射与函数」；没配或 JSON 坏掉返回 null，调用方一律按「判不了」处理，不拿它当「没问题」 */
    private List<FieldRuleDTO> parsedRules(DispatchInfo mapping)
    {
        if (StringUtils.isEmpty(mapping.getFieldRules())) return null;
        try
        {
            return parseFieldRules(mapping.getFieldRules());
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 调度 {} 的字段规则 JSON 解析失败，按无法判定处理: fieldRulesLength={}",
                    mapping.getId(), mapping.getFieldRules() == null ? 0 : mapping.getFieldRules().length(), e);
            return null;
        }
    }

    /** 映射里写成「纯列名」的源字段：只核对这一类，表达式和伪 token 交回运行期 */
    private List<String> declaredRuleSourceFields(DispatchInfo mapping)
    {
        List<String> out = new ArrayList<>();
        List<FieldRuleDTO> rules = parsedRules(mapping);
        if (rules == null) return out;
        for (FieldRuleDTO r : rules)
        {
            String sf = r.getSourceField();
            if (StringUtils.isNotEmpty(sf) && sf.matches("[A-Za-z_][A-Za-z0-9_]{0,63}") && !out.contains(sf))
            {
                out.add(sf);
            }
        }
        return out;
    }

    /** 规则里出现过的全部标识符(含写在表达式里的)：只用来少报「这列没搬」，不做列存在性判断 */
    private Set<String> referencedColumnTokens(DispatchInfo mapping)
    {
        Set<String> out = new HashSet<>();
        List<FieldRuleDTO> rules = parsedRules(mapping);
        if (rules == null) return out;
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("[A-Za-z_][A-Za-z0-9_]{1,63}");
        for (FieldRuleDTO r : rules)
        {
            String sf = r.getSourceField();
            if (StringUtils.isEmpty(sf)) continue;
            java.util.regex.Matcher m = p.matcher(sf);
            while (m.find())
            {
                out.add(m.group().toLowerCase());
            }
        }
        return out;
    }

    /** 拿源列清单：物理表走 information_schema，SQL 视图/自定义 SQL 走一次 1 行样本查询；判不了返回 null */
    private Set<String> sourceColumnNames(DispatchInfo mapping)
    {
        Set<String> available = new HashSet<>();
        try
        {
            if (StringUtils.isNotEmpty(mapping.getSourceTable())
                    && !"SQLDEV".equals(normalizeSourceType(mapping.getSourceType())))
            {
                List<Map<String, Object>> cols = sqlExecutorService.listTableColumns(
                        mapping.getSourceName(), mapping.getSourceDatabase(), mapping.getSourceTable());
                if (cols == null || cols.isEmpty())
                {
                    log.warn("[字段映射] 源表 {} 列信息不可用，跳过源列比对", mapping.getSourceTable());
                    return null;
                }
                for (Map<String, Object> c : cols)
                {
                    Object name = c.get("column_name");
                    if (name != null) available.add(String.valueOf(name).toLowerCase());
                }
                return available;
            }
            DataMappingRequest probe = new DataMappingRequest();
            resolveSource(mapping, probe);
            SqlExecuteRequest q = new SqlExecuteRequest();
            q.setSourceName(probe.getSourceName());
            q.setDatabaseName(probe.getSourceDatabase());
            q.setSql(probe.getSourceSql());
            q.setParams(probe.getSourceParams());
            q.setPageNum(1);
            q.setPageSize(1);
            q.setReadOnly(true);
            SqlExecuteResult r = sqlExecutorService.executeSql(q);
            if (r == null || !Boolean.TRUE.equals(r.getSuccess()) || r.getColumns() == null)
            {
                log.warn("[字段映射] 源查询不可用，跳过源列比对: {}", r == null ? "无返回" : r.getErrorMsg());
                return null;
            }
            for (String name : r.getColumns())
            {
                if (StringUtils.isNotEmpty(name)) available.add(name.toLowerCase());
            }
            return available;
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 源列信息获取失败，跳过源列比对: dispatchId={}, sourceTable={}",
                    mapping.getId(), mapping.getSourceTable(), e);
            return null;
        }
    }

    /** 映射引用了、取数结果里却没有的列——列名写错，运行期只会静默拿到 null */
    private List<String> missingRuleSourceColumns(DispatchInfo mapping, Set<String> available)
    {
        List<String> out = new ArrayList<>();
        if (available == null) return out;
        for (String sf : declaredRuleSourceFields(mapping))
        {
            if (!available.contains(sf.toLowerCase())) out.add(sf);
        }
        return out;
    }

    /**
     * 「字段映射与函数」里目标列自身的形状问题。
     * <p>目标列留空会拼出 `INSERT INTO t (null, ...)`；两行写成仅大小写不同的同名列
     * (如 Src_Key 与 src_key)在数据库看来是重复列，报错信息完全指不回是哪一行配置。
     * 这两类都在保存/试跑时点名，不留到运行期逐行失败。</p>
     */
    private List<String> malformedRuleTargetColumns(DispatchInfo mapping)
    {
        List<String> out = new ArrayList<>();
        if (StringUtils.isEmpty(mapping.getFieldRules())) return out;
        List<FieldRuleDTO> rules;
        try
        {
            rules = parseFieldRules(mapping.getFieldRules());
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 调度 {} 的字段规则 JSON 解析失败，跳过目标列形状校验: fieldRulesLength={}",
                    mapping.getId(), mapping.getFieldRules().length(), e);
            return out;
        }
        Set<String> seen = new HashSet<>();
        for (FieldRuleDTO r : rules)
        {
            String tf = r.getTargetField();
            String msg = null;
            if (StringUtils.isEmpty(tf))
            {
                msg = "有规则没填目标列(源字段 " + r.getSourceField() + ")";
            }
            else if (!seen.add(tf.toLowerCase()))
            {
                msg = "目标列重复(不区分大小写): " + tf;
            }
            if (msg != null && !out.contains(msg)) out.add(msg);
        }
        return out;
    }

    private void validateRuleTargetColumns(DispatchInfo mapping)
    {
        List<String> bad = malformedRuleTargetColumns(mapping);
        if (!bad.isEmpty())
        {
            throw new ServiceException("「字段映射与函数」配置有误: " + String.join("; ", bad));
        }
    }

    /**
     * 「字段映射与函数」里没有任何映射指向的目标必填列。
     *
     * <p>判据与运行期写入共用一份：目标表上 NOT NULL、无默认值、库不会自己生成(非生成列/非自增)、
     * 引擎也不补(那个 bigint 主键由雪花填充)的列，INSERT/UPSERT 时必须由映射给值。
     * 漏一条的后果不是这一行失败，而是整批回滚：MySQL 1364 Field 'xxx' doesn't have a default value，
     * 往往要等源库连通、第一次真同步跑到才暴露——所以在保存和试跑时就拦下。</p>
     */
    private List<String> missingTargetRequiredColumns(DispatchInfo mapping)
    {
        List<String> out = new ArrayList<>();
        // 组织域受控同步只更新已存在组织的部分字段，不走通用 INSERT/UPSERT 必填列校验
        if (OrgSyncTargets.isManaged(mapping.getTargetTable())) return out;
        String op = mapping.getOperationType() == null ? "" : mapping.getOperationType().toUpperCase();
        // 纯 UPDATE 不新增行，必填列由库里已有值兜住
        if (!"INSERT".equals(op) && !"UPSERT".equals(op)) return out;
        if (StringUtils.isEmpty(mapping.getTargetTable()) || StringUtils.isEmpty(mapping.getTargetSourceName())) return out;
        if (StringUtils.isEmpty(mapping.getFieldRules())) return out;   // 没有映射可判，交给「映射为空」本身的处理
        List<FieldRuleDTO> rules;
        try
        {
            rules = parseFieldRules(mapping.getFieldRules());
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 调度 {} 的字段规则 JSON 解析失败，跳过必填列校验: fieldRulesLength={}",
                    mapping.getId(), mapping.getFieldRules().length(), e);
            return out;
        }
        Set<String> mapped = new HashSet<>();
        for (FieldRuleDTO r : rules)
        {
            if (StringUtils.isNotEmpty(r.getTargetField())) mapped.add(r.getTargetField().toLowerCase());
        }
        if (mapped.isEmpty()) return out;
        List<String> required;
        try
        {
            required = sqlExecutorService.requiredInputColumns(
                    mapping.getTargetSourceName(), mapping.getTargetDatabase(), mapping.getTargetTable());
        }
        catch (Exception e)
        {
            // 连不上目标库/表元数据取不到：判不了，不拿「判不了」当「有问题」，也不当「没问题」
            log.warn("[字段映射] 调度 {} 目标表 {} 必填列元数据不可用，跳过该项目标",
                    mapping.getId(), mapping.getTargetTable(), e);
            return out;
        }
        if (required == null || required.isEmpty()) return out;
        for (String c : required)
        {
            if (!mapped.contains(c.toLowerCase())) out.add(c);
        }
        return out;
    }

    /** 保存/试跑时拦下：这些列不给值，第一次同步就是整批 1364 */
    private void validateTargetRequiredColumns(DispatchInfo mapping)
    {
        List<String> missing = missingTargetRequiredColumns(mapping);
        if (!missing.isEmpty())
        {
            throw new ServiceException("目标表 " + mapping.getTargetTable()
                    + " 这些列 NOT NULL 且没有默认值，库和引擎都不会自己填，但「字段映射与函数」里没有一条映射指向它: "
                    + String.join(", ", missing)
                    + "（同步时整批会失败：Field '…' doesn't have a default value；"
                    + "请补映射，或确认该列确实需要后在库上改为可空/给默认值）");
        }
    }

    /** 执行期只告警不中断：历史配置不应因为这条校验突然停跑，但 1364 风险要留在日志里 */
    private void warnTargetRequiredColumns(DispatchInfo mapping)
    {
        List<String> missing = missingTargetRequiredColumns(mapping);
        if (!missing.isEmpty())
        {
            log.warn("[字段映射] 调度 {} 的目标表 {} 有必填列没有映射(首次写入会整批报 1364): {}",
                    mapping.getId(), mapping.getTargetTable(), String.join(", ", missing));
        }
    }

    /** 字段映射里第一个勾选「主键」的规则——两端匹配键的唯一来源 */
    private FieldRuleDTO primaryKeyRule(List<FieldRuleDTO> rules)
    {
        if (rules == null) return null;
        for (FieldRuleDTO r : rules)
        {
            if (Boolean.TRUE.equals(r.getIsPrimaryKey()) && StringUtils.isNotEmpty(r.getSourceField()))
            {
                return r;
            }
        }
        return null;
    }

    /** 解析字段规则取主键行；JSON 坏掉时不阻断主流程(保存校验另有入口报格式错误) */
    private FieldRuleDTO primaryKeyRuleOf(String fieldRulesJson)
    {
        if (StringUtils.isEmpty(fieldRulesJson)) return null;
        try
        {
            return primaryKeyRule(parseFieldRules(fieldRulesJson));
        }
        catch (Exception e)
        {
            log.warn("[字段映射] 字段规则 JSON 解析失败，跳过主键规则推导: fieldRulesLength={}",
                    fieldRulesJson.length(), e);
            return null;
        }
    }

    /**
     * 把「勾选主键的那一行」落成两端匹配键：源端匹配列 = 该行源字段，目标判重列 = 该行目标字段。
     *
     * <p>界面上判重键只有「主键」这一个勾选框，之前只推导出源端匹配列，目标端留空就静默落到
     * outkey 并给目标表补一个脏列(物料表上那个无注释的 outkey 就是这么来的)。这里补齐另一端，
     * 已显式填过的值一律不覆盖。</p>
     */
    private void applyKeyFromPrimaryRule(DispatchInfo mapping)
    {
        if (StringUtils.isNotEmpty(mapping.getUpdateKey()) && StringUtils.isNotEmpty(mapping.getSourceOutKey()))
        {
            return;
        }
        FieldRuleDTO pk = primaryKeyRuleOf(mapping.getFieldRules());
        if (pk == null) return;
        if (StringUtils.isEmpty(mapping.getSourceOutKey()))
        {
            mapping.setSourceOutKey(pk.getSourceField());
        }
        if (StringUtils.isEmpty(mapping.getUpdateKey()) && StringUtils.isNotEmpty(pk.getTargetField()))
        {
            mapping.setUpdateKey(pk.getTargetField());
        }
    }

    @Override
    public int deleteDispatchInfoByIds(Long[] ids)
    {
        int rows = sysFieldMappingMapper.deleteBatchIds(java.util.Arrays.asList(ids));
        // 数据删除成功后再摘任务：事件同步派发，监听方异常只记日志，不影响删除结果
        for (Long id : ids)
        {
            publishScheduleDelete(id);
        }
        return rows;
    }

    @Override
    public int deleteDispatchInfoById(Long id)
    {
        int rows = sysFieldMappingMapper.deleteById(id);
        publishScheduleDelete(id);
        return rows;
    }

    /**
     * 通知 quartz 侧同步 sys_job：cron 有效则注册/更新，否则摘除。
     * 事件在进程内同步派发，监听方已自行吞异常，这里再兜一层，避免调度同步拖垮保存主流程。
     */
    private void publishScheduleUpsert(DispatchInfo d)
    {
        if (d == null || d.getId() == null)
        {
            return;
        }
        try
        {
            eventPublisher.publishEvent(DispatchScheduleEvent.upsert(d, currentUsername()));
        }
        catch (Exception e)
        {
            log.error("数据调度Quartz任务同步事件发布失败: dispatchId={}", d.getId(), e);
        }
    }

    /** 通知 quartz 侧摘除调度单对应的 sys_job 记录 */
    private void publishScheduleDelete(Long dispatchId)
    {
        if (dispatchId == null)
        {
            return;
        }
        try
        {
            eventPublisher.publishEvent(DispatchScheduleEvent.delete(dispatchId, currentUsername()));
        }
        catch (Exception e)
        {
            log.error("数据调度Quartz任务删除事件发布失败: dispatchId={}", dispatchId, e);
        }
    }

    @Override
    public TransformResult executeFieldMapping(Long id)
    {
        return executeFieldMapping(id, null);
    }

    @Override
    public TransformResult executeFieldMapping(Long id, String triggerSource)
    {
        return doExecute(id, false, null, currentUsername(), triggerSource);
    }

    /**
     * 异步执行：先返回批次ID，线程池里推进。
     *
     * <p>同步接口在浏览器侧是长连接，几万行的批次会撞网关超时；改成提交后轮询，
     * 既能看到逐批进度，也支持随时取消。</p>
     */
    @Override
    public Long executeFieldMappingAsync(Long id, boolean forceFull)
    {
        DispatchInfo mapping = selectDispatchInfoById(id);
        if (mapping == null)
        {
            throw new ServiceException("字段映射配置不存在");
        }
        // 同一配置串行：并发写同一张目标表会互相覆盖，增量水位也会互相穿越
        DispatchRunProgress running = findRunningByMapping(id);
        if (running != null)
        {
            throw new ServiceException("该调度已有批次正在执行(批次 " + running.getRunId() + ")，请等待完成或先取消");
        }
        evictExpiredRuns();

        long runId = IdWorker.getId();
        DispatchRunProgress state = newRun(runId, mapping, forceFull);
        runs.put(runId, state);
        final String operator = currentUsername();
        try
        {
            diExecutor().submit(() -> {
                try
                {
                    doExecute(id, forceFull, state, operator, null);
                }
                catch (Throwable t)
                {
                    // doExecute 内部已落日志与终态，这里只兜底线程边界，避免异常静默吞掉
                    log.error("异步同步异常 mappingId={}", id, t);
                }
            });
        }
        catch (RejectedExecutionException e)
        {
            runs.remove(runId);
            throw new ServiceException("异步同步队列已满(默认 200 个批次)，请稍后再试");
        }
        return runId;
    }

    @Override
    public DispatchRunProgress getRunProgress(Long runId)
    {
        if (runId == null)
        {
            return null;
        }
        DispatchRunProgress live = runs.get(runId);
        if (live != null)
        {
            return live;
        }
        // 内存中没有(已结束回收/服务重启)时回落到日志表快照，前端始终能渲染出一个结果
        DispatchLog row = sysDataMappingLogService.selectDispatchLogById(runId);
        if (row == null)
        {
            return null;
        }
        DispatchRunProgress p = new DispatchRunProgress();
        p.setRunId(row.getId());
        p.setMappingId(row.getDispatchId());
        p.setMappingName(row.getDispatchName());
        p.setTargetTable(row.getTargetTable());
        p.setStatus(row.getStatus());
        p.setPhase(row.getPhase());
        p.setWmFrom(row.getWmFrom());
        p.setWmTo(row.getWmTo());
        p.setRowsRead(nz(row.getRowsRead()));
        p.setSuccessCount(nz(row.getSuccessCount()));
        p.setFailCount(nz(row.getFailCount()));
        p.setBatchCount(nz(row.getBatchCount()));
        p.setStartTime(row.getStartTime());
        p.setEndTime(row.getEndTime());
        p.setMessage(StringUtils.isNotEmpty(row.getErrorMsg()) ? row.getErrorMsg() : "该批次已结束");
        return p;
    }

    @Override
    public boolean cancelRun(Long runId)
    {
        DispatchRunProgress live = runId == null ? null : runs.get(runId);
        if (live == null || !"2".equals(live.getStatus()))
        {
            return false;
        }
        live.requestCancel();
        live.setMessage("已请求取消：当前批次写完后停止，已提交数据不回滚，同步位置不更新");
        return true;
    }

    @Override
    public int resetWatermark(Long id, String value)
    {
        DispatchInfo mapping = selectDispatchInfoById(id);
        if (mapping == null)
        {
            throw new ServiceException("字段映射配置不存在");
        }
        boolean clear = StringUtils.isEmpty(value);
        LambdaUpdateWrapper<DispatchInfo> w = new LambdaUpdateWrapper<>();
        w.eq(DispatchInfo::getId, id).set(DispatchInfo::getWmCurrent, clear ? null : value.trim());
        int n = sysFieldMappingMapper.update(null, w);
        log.info("[同步策略] 调度 {} 同步位置{}{}", id, clear ? "已清空(下次增量从起点重跑)" : "已设置为 ", clear ? "" : value.trim());
        return n;
    }

    /**
     * 候选水位列：物理表源走 information_schema 列信息，SQL 视图源取一行样本按值类型推断。
     * 只推荐单调度可单调递增的列(时间/自增/编号)，枚举类文本列标记为不推荐。
     */
    @Override
    public List<Map<String, Object>> wmCandidates(Long id)
    {
        DispatchInfo mapping = selectDispatchInfoById(id);
        if (mapping == null)
        {
            throw new ServiceException("字段映射配置不存在");
        }
        List<Map<String, Object>> out = new ArrayList<>();
        if (StringUtils.isNotEmpty(mapping.getSourceTable()) && !"SQLDEV".equals(normalizeSourceType(mapping.getSourceType())))
        {
            List<Map<String, Object>> cols = sqlExecutorService.listTableColumns(
                    mapping.getSourceName(), mapping.getSourceDatabase(), mapping.getSourceTable());
            for (Map<String, Object> c : cols)
            {
                String name = str(c.get("column_name"));
                if (StringUtils.isEmpty(name))
                {
                    continue;
                }
                String dataType = StringUtils.lowerCase(str(c.get("data_type")));
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("column", name);
                item.put("dataType", dataType);
                item.put("comment", str(c.get("column_comment")));
                String kind = kindOfDataType(dataType);
                item.put("wmKind", kind);
                item.put("recommended", recommend(name, kind));
                out.add(item);
            }
        }
        else
        {
            // 视图/自定义 SQL：取 1 行样本，用 JDBC 返回的 Java 类型推断
            DataMappingRequest probe = new DataMappingRequest();
            resolveSource(mapping, probe);
            SqlExecuteRequest q = new SqlExecuteRequest();
            q.setSourceName(probe.getSourceName());
            q.setDatabaseName(probe.getSourceDatabase());
            q.setSql(probe.getSourceSql());
            q.setParams(probe.getSourceParams());
            q.setPageNum(1);
            q.setPageSize(1);
            q.setReadOnly(true);
            SqlExecuteResult r = sqlExecutorService.executeSql(q);
            if (r == null || !Boolean.TRUE.equals(r.getSuccess()))
            {
                throw new ServiceException("源查询不可用，无法列出增量标记列: "
                        + (r == null ? "无返回" : r.getErrorMsg()));
            }
            List<String> cols = r.getColumns();
            Map<String, Object> sample = (r.getRows() == null || r.getRows().isEmpty()) ? null : r.getRows().get(0);
            if (cols != null)
            {
                for (String name : cols)
                {
                    Object v = sample == null ? null : sample.get(name);
                    String kind = v instanceof java.util.Date ? "TIME"
                            : (v instanceof Number ? "NUMBER" : v == null ? "UNKNOWN" : "TEXT");
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("column", name);
                    item.put("dataType", v == null ? "" : v.getClass().getSimpleName());
                    item.put("comment", "");
                    item.put("wmKind", kind);
                    item.put("recommended", recommend(name, kind));
                    out.add(item);
                }
            }
        }
        // 推荐优先，其次按列名，方便下拉直接命中最佳水位列
        out.sort((a, b) -> {
            int ra = Boolean.TRUE.equals(a.get("recommended")) ? 0 : 1;
            int rb = Boolean.TRUE.equals(b.get("recommended")) ? 0 : 1;
            if (ra != rb) return ra - rb;
            return String.valueOf(a.get("column")).compareToIgnoreCase(String.valueOf(b.get("column")));
        });
        return out;
    }

    /** 按数据类型归类水位可比较性 */
    private String kindOfDataType(String dataType)
    {
        if (StringUtils.isEmpty(dataType)) return "TEXT";
        if (dataType.contains("date") || dataType.contains("time")) return "TIME";
        if (dataType.contains("int") || dataType.contains("decimal") || dataType.contains("numeric")
                || dataType.contains("float") || dataType.contains("double") || dataType.contains("serial")) return "NUMBER";
        return "TEXT";
    }

    /**
     * 是否推荐作为水位列。只认可"单调不回退"的列：
     * 时间类(update_time/create_time/last_sync)与自增/序列数值类；
     * 名称、状态、金额等会回改的列一律不推荐——水位过滤会让改动永远同步不到。
     */
    private boolean recommend(String column, String wmKind)
    {
        String c = StringUtils.lowerCase(column);
        if (StringUtils.isEmpty(c))
        {
            return false;
        }
        if ("TIME".equals(wmKind))
        {
            return c.contains("update") || c.contains("modify") || c.contains("sync")
                    || c.contains("time") || c.contains("date") || c.contains("stamp");
        }
        if ("NUMBER".equals(wmKind))
        {
            return c.equals("id") || c.endsWith("_id") || c.endsWith("seq") || c.endsWith("_no");
        }
        return false;
    }

    private String str(Object o)
    {
        return o == null ? null : String.valueOf(o);
    }

    private int nz(Integer i)
    {
        return i == null ? 0 : i;
    }

    private static String asString(Object value)
    {
        return value == null ? null : String.valueOf(value);
    }

    private static int asInt(Object value)
    {
        if (value == null)
        {
            return 0;
        }
        if (value instanceof Number)
        {
            return ((Number) value).intValue();
        }
        try
        {
            return Integer.parseInt(String.valueOf(value).trim());
        }
        catch (NumberFormatException e)
        {
            log.warn("结果字段整数值解析失败，按 0 处理: rawType={}", value.getClass().getName(), e);
            return 0;
        }
    }

    /**
     * 把调度上的同步策略映射到数据映射请求。
     *
     * @param forceFull 全量重跑：忽略增量模式与既有水位(整表重搬)，但成功后仍推进水位
     */
    private void applySyncStrategy(DispatchInfo mapping, DataMappingRequest request, boolean forceFull)
    {
        String mode = forceFull ? "FULL"
                : (StringUtils.isNotEmpty(mapping.getSyncMode()) ? mapping.getSyncMode().toUpperCase() : "FULL");
        request.setSyncMode(mode);
        request.setBatchSize(mapping.getBatchSize());
        request.setMaxRowsPerRun(mapping.getMaxRowsPerRun());
        request.setWmSafeLagSec(mapping.getWmSafeLagSec());
        request.setAutoAddColumn(mapping.getAutoAddColumn());
        request.setFilterExpr(StringUtils.trimToNull(mapping.getFilterExpr()));
        if (!"INCR".equals(mode))
        {
            // 全量(含全量重跑)不按水位过滤，但要照样登记水位列，让引擎记录本次读到的最大水位：
            // 不登记则 hasWm=false，一次成功的整表重搬既不推 wm_current 也不写 last_sync_time，与本方法注释的承诺相反。
            // 但设了单次上限的全量读是按「第一列」截断的（applyWatermark 只在增量模式按水位排序），
            // 截断后读到的最大值不能代表"这之前的都搬完了"，所以那种跑法仍然不推水位。
            boolean capped = mapping.getMaxRowsPerRun() != null && mapping.getMaxRowsPerRun() > 0;
            if (StringUtils.isNotEmpty(mapping.getWmColumn()) && !capped)
            {
                request.setWmColumn(mapping.getWmColumn().trim());
                request.setWmDataType(mapping.getWmDataType());
            }
            return;
        }
        if (StringUtils.isEmpty(mapping.getWmColumn()))
        {
            throw new ServiceException("增量同步必须指定增量标记列，请在「同步策略」中选择源端的时间列或递增编号列");
        }
        // 起点：优先用上次推进到的水位；首次增量用配置的水位起点；都为空则等价首跑全量(整表搬一次并落水位)
        String from = StringUtils.isNotEmpty(mapping.getWmCurrent()) ? mapping.getWmCurrent() : mapping.getWmInit();
        request.setWmColumn(mapping.getWmColumn().trim());
        request.setWmDataType(mapping.getWmDataType());
        request.setWmFrom(StringUtils.isNotEmpty(from) ? from.trim() : null);
    }

    /** 水位值是否能存进 varchar(255) 列：超长时既不推进水位，也不能把原值写进运行日志 */
    private static boolean wmValueTooLong(String wm)
    {
        return wm != null && wm.length() > WM_VALUE_MAX_LEN;
    }

    /** 运行日志的水位快照：列宽 255，超长只留前 252 字符加省略号；完整长度由 error_msg 说明 */
    private static String wmLogValue(String wm)
    {
        if (wm == null || wm.length() <= WM_VALUE_MAX_LEN) return wm;
        int end = WM_VALUE_MAX_LEN - 3;
        // 别把代理对(emoji 等)劈成半个：半个字符会被 MySQL 当成非法编码拒收
        if (Character.isHighSurrogate(wm.charAt(end - 1))) end--;
        return wm.substring(0, end) + "...";
    }

    /** 只在"未取消 + 零失败"时推进水位：有任何失败行就停在原地，重跑仍会覆盖这段区间 */
    private void advanceWatermark(Long id, String wmTo)
    {
        // 兜底：调用方已按 255 拦截，这里再拦一次，防止以后新增调用点绕过校验
        if (wmValueTooLong(wmTo))
        {
            throw new ServiceException("同步位置值过长(" + wmTo.length() + " 字符)，水位列最多保存 " + WM_VALUE_MAX_LEN + " 字符");
        }
        LambdaUpdateWrapper<DispatchInfo> w = new LambdaUpdateWrapper<>();
        w.eq(DispatchInfo::getId, id)
                .set(DispatchInfo::getWmCurrent, wmTo)
                .set(DispatchInfo::getLastSyncTime, new Date());
        sysFieldMappingMapper.update(null, w);
    }

    /** 操作人：HTTP 线程取登录用户；Quartz/异步线程无上下文时回落到配置创建人 */
    private String currentUsername()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Throwable t)
        {
            log.warn("获取当前登录用户失败，按无登录态处理", t);
            return null;
        }
    }

    private String operatorName(DispatchInfo mapping, String operator)
    {
        if (operator != null)
        {
            return operator;
        }
        return mapping.getCreateBy();
    }

    /**
     * 解析操作人ID：优先当前登录态；无登录态(Quartz/异步线程)按执行人或配置创建人账号反查用户ID。
     * 查不到返回 null，由组织域受控写入 fail-closed 拒绝（审计留痕必须有操作人）。
     */
    private Long resolveOperatorId(String operator, DispatchInfo mapping)
    {
        try
        {
            Long uid = SecurityUtils.getUserId();
            if (uid != null)
            {
                return uid;
            }
        }
        catch (RuntimeException ignore)
        {
            // 无登录态：走账号反查
            log.warn("获取当前登录用户ID失败，改按账号反查操作人", ignore);
        }
        String username = StringUtils.isNotEmpty(operator) ? operator : (mapping == null ? null : mapping.getCreateBy());
        if (StringUtils.isEmpty(username) || sysUserService == null)
        {
            return null;
        }
        try
        {
            User user = sysUserService.selectUserByUserName(username);
            return user == null ? null : user.getUserId();
        }
        catch (Exception e)
        {
            log.warn("[DI] 解析操作人失败, username={}", username, e);
            return null;
        }
    }

    /**
     * Q073/BORY-12-0148 运行日志触发来源口径：显式覆盖只接受白名单值(REPLAY/API)，
     * 未知值回落登录态推断，避免借覆盖入口伪造审计；无覆盖时与旧口径逐字一致。
     */
    static String resolveTriggerSource(String operator, String triggerSource)
    {
        if (DispatchLog.TRIGGER_REPLAY.equals(triggerSource) || DispatchLog.TRIGGER_API.equals(triggerSource))
        {
            return triggerSource;
        }
        return operator != null ? DispatchLog.TRIGGER_MANUAL : DispatchLog.TRIGGER_JOB;
    }

    private DispatchRunProgress newRun(Long runId, DispatchInfo mapping, boolean forceFull)
    {
        DispatchRunProgress p = new DispatchRunProgress();
        p.setRunId(runId);
        p.setMappingId(mapping.getId());
        p.setMappingName(mapping.getName());
        p.setTargetTable(mapping.getTargetTable());
        p.setStatus("2");
        p.setPhase("PREPARING");
        p.setSyncMode(forceFull ? "FULL" : mapping.getSyncMode());
        p.setWmTo(null);
        p.setStartTime(new Date());
        p.setExpireAt(System.currentTimeMillis() + PROGRESS_RETAIN_MS);
        return p;
    }

    private DispatchRunProgress findRunningByMapping(Long mappingId)
    {
        for (DispatchRunProgress p : runs.values())
        {
            if ("2".equals(p.getStatus()) && mappingId.equals(p.getMappingId())
                    && p.getExpireAt() > System.currentTimeMillis())
            {
                return p;
            }
        }
        return null;
    }

    /** 已结束批次保留一段时间供前端读取终态，之后回收内存 */
    private void evictExpiredRuns()
    {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Long, DispatchRunProgress>> it = runs.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<Long, DispatchRunProgress> e = it.next();
            DispatchRunProgress p = e.getValue();
            if (!"2".equals(p.getStatus()) && p.getExpireAt() < now)
            {
                it.remove();
            }
        }
    }

    /** 异步同步专用线程池(线程数取 di.sync.threads，运行中改配置即时生效) */
    private ThreadPoolExecutor diExecutor()
    {
        int want = settings != null ? settings.syncThreads() : DEFAULT_SYNC_THREADS;
        ThreadPoolExecutor ex = diExecutorRef;
        if (ex == null)
        {
            synchronized (this)
            {
                if (diExecutorRef == null)
                {
                    diExecutorRef = new ThreadPoolExecutor(want, want, 60L, TimeUnit.SECONDS,
                            new LinkedBlockingQueue<>(DI_QUEUE_CAPACITY),
                            r -> {
                                Thread t = new Thread(r, "di-sync-" + diThreadSeq.incrementAndGet());
                                t.setDaemon(true);
                                return t;
                            },
                            new ThreadPoolExecutor.AbortPolicy());
                    diExecutorRef.allowCoreThreadTimeOut(true);
                }
                ex = diExecutorRef;
            }
        }
        if (ex.getCorePoolSize() != want)
        {
            // 调整顺序不能反：先扩大 max 再扩 core，先缩 core 再缩 max，否则 max<core 会抛异常
            if (want > ex.getCorePoolSize())
            {
                ex.setMaximumPoolSize(want);
                ex.setCorePoolSize(want);
            }
            else
            {
                ex.setCorePoolSize(want);
                ex.setMaximumPoolSize(want);
            }
        }
        return ex;
    }

    @PreDestroy
    public void shutdownDiExecutor()
    {
        ThreadPoolExecutor ex = diExecutorRef;
        if (ex != null)
        {
            ex.shutdownNow();
        }
    }

    /** 日志保留与假运行中收敛：跟着执行顺带做，最多每 6 小时一次，不额外起定时任务 */
    private void runMaintenanceIfDue()
    {
        long now = System.currentTimeMillis();
        long last = lastMaintainAt.get();
        if (now - last < MAINTAIN_INTERVAL_MS)
        {
            return;
        }
        if (!lastMaintainAt.compareAndSet(last, now))
        {
            return;
        }
        try
        {
            int keepDays = settings != null ? settings.runlogKeepDays() : DEFAULT_KEEP_DAYS;
            sysDataMappingLogService.purgeDispatchLogs(keepDays);
            Calendar c = Calendar.getInstance();
            c.add(Calendar.HOUR_OF_DAY, -STALE_RUNNING_HOURS);
            sysDataMappingLogService.failStaleRunningLogs(c.getTime());
        }
        catch (Exception e)
        {
            log.warn("运行日志维护失败", e);
        }
    }

    /**
     * 执行一次数据调度(同步/异步共用)。
     *
     * <p>批次日志采用"先落运行中、再回写终态"：几万行的任务如果只在结束时插一条，
     * 中途崩溃就完全没有痕迹，运维无法判断是卡在源端还是根本没触发。</p>
     *
     * @param forceFull 强制全量重跑
     * @param state     内存进度对象；同步入口传 null 时内部自建并注册，便于运行日志页也能取消
     * @param operator  操作人登录账号；null 时回落到配置创建人
     * @param triggerSource 触发来源覆盖（REPLAY/API）；null 时按登录态推断 MANUAL/JOB
     */
    private TransformResult doExecute(Long id, boolean forceFull, DispatchRunProgress state, String operator, String triggerSource)
    {
        DispatchInfo mapping = selectDispatchInfoById(id);
        if (mapping == null)
        {
            throw new ServiceException("字段映射配置不存在");
        }

        TransformResult result = new TransformResult();
        String runLockKey = "bory:di:run:" + id;
        String runLockToken = DistributedLockUtils.tryLock(runLockKey, Duration.ofHours(6));
        if (runLockToken == null)
        {
            result.setSuccess(false);
            result.setMessage("该调度正在其他实例执行，本次跳过");
            if (state != null)
            {
                state.setStatus("1");
                state.setPhase("FAILED");
                state.setEndTime(new Date());
                state.setMessage(result.getMessage());
                state.setExpireAt(System.currentTimeMillis() + PROGRESS_RETAIN_MS);
            }
            log.info("调度[{}]正在其他实例执行，本次跳过, mappingId={}", mapping.getName(), id);
            return result;
        }
        long runId = (state != null && state.getRunId() != null) ? state.getRunId() : IdWorker.getId();
        if (state == null)
        {
            state = newRun(runId, mapping, forceFull);
            runs.put(runId, state);
        }
        state.setPhase("PREPARING");

        DispatchLog execLog = new DispatchLog();
        execLog.setId(runId);
        execLog.setDispatchId(id);
        execLog.setDispatchName(mapping.getName());
        execLog.setSourceName(mapping.getSourceName());
        execLog.setTargetName(mapping.getTargetSourceName());
        execLog.setTargetTable(mapping.getTargetTable());
        execLog.setOperationType(mapping.getOperationType());
        execLog.setStartTime(new Date());
        execLog.setCreateBy(operatorName(mapping, operator));
        execLog.setGmtCreate(DateUtils.getNowDate());
        execLog.setStatus("2");
        execLog.setPhase("PREPARING");
        execLog.setSuccessCount(0);
        execLog.setFailCount(0);
        execLog.setTotalCount(0);
        execLog.setRowsRead(0);
        execLog.setBatchCount(0);
        // operator 为空 = 没有登录态 = Quartz 线程（见 currentUsername 的 catch 返回 null）；
        // Q073：失败批次重跑等显式来源优先，补偿审计不再混入日常手工执行
        execLog.setTriggerSource(resolveTriggerSource(operator, triggerSource));
        execLog.setSyncMode(forceFull ? "FULL" : mapping.getSyncMode());
        execLog.setConfigVersion(mapping.getConfigVersion());

        final DispatchRunProgress progress = state;
        final AtomicLong lastFlushAt = new AtomicLong(0L);
        boolean logPersisted = false;
        long startTime = System.currentTimeMillis();
        try
        {
            // 解析字段规则
            List<FieldRuleDTO> rules = parseFieldRules(mapping.getFieldRules());

            // 两端匹配键统一由「字段映射勾选的主键」决定(旧配置已显式填过则不覆盖)
            applyKeyFromPrimaryRule(mapping);
            String effectiveSourceOutKey = mapping.getSourceOutKey();

            // 源字段被改名/删列时运行期只会静默写空值，这里留一条可查的告警(不中断已在跑的调度)
            warnRuleSourceColumns(mapping);
            warnTargetRequiredColumns(mapping);

            // 一次性加载启用函数库，供运行时按 functionId 求值
            final Map<Long, DispatchFunction> functionMap = loadFunctionMap();

            // 构建数据映射请求：按 sourceType 解析源查询(数据源/数据开发/数据标准)
            DataMappingRequest request = new DataMappingRequest();
            resolveSource(mapping, request);
            request.setTargetSourceName(mapping.getTargetSourceName());
            request.setTargetDatabase(mapping.getTargetDatabase());
            request.setTargetTable(mapping.getTargetTable());
            request.setOperationType(mapping.getOperationType());
            request.setUpdateKey(mapping.getUpdateKey());
            request.setSourceOutKey(effectiveSourceOutKey);
            request.setOperatorId(resolveOperatorId(operator, mapping));

            // 行转换器：写入前先做字段映射+函数处理(修复现网执行链路未应用函数的缺陷)
            // LOOKUP 反查器在这一趟的作用域里建，未命中的行由转换器丢弃并把原因回传引擎
            final TransformCtx transformCtx = newTransformCtx(rules, functionMap, mapping, request);
            request.setRowTransformer(row -> transformRow(row, transformCtx));

            // 同步策略：增量水位/批大小/单次上限/是否自动补列
            applySyncStrategy(mapping, request, forceFull);
            execLog.setWmFrom(request.getWmFrom());
            progress.setWmFrom(request.getWmFrom());
            progress.setSyncMode(request.getSyncMode());
            result.setWmFrom(request.getWmFrom());

            // 先落一条"运行中"日志：异步执行、进度轮询、取消都以这一行为锚点
            sysDataMappingLogService.insertDispatchLog(execLog);
            logPersisted = true;
            runMaintenanceIfDue();

            request.setProgressListener(p -> {
                applyProgress(progress, p);
                long now = System.currentTimeMillis();
                long last = lastFlushAt.get();
                // 进度回写限流：每批都 UPDATE 一次日志表会拖慢写入，2 秒一跳足够
                if (now - last >= PROGRESS_FLUSH_MS && lastFlushAt.compareAndSet(last, now))
                {
                    flushProgress(execLog.getId(), p);
                }
            });
            request.setCancelSignal(progress::isCancelRequested);

            // 执行数据映射
            Map<String, Object> execResult = sqlExecutorService.executeDataMapping(request);

            int successCount = asInt(execResult.get("successCount"));
            int writtenCount = execResult.get("writtenCount") == null ? successCount : asInt(execResult.get("writtenCount"));
            int failCount = asInt(execResult.get("failCount"));
            int skippedCount = asInt(execResult.get("skippedCount"));
            int rowsRead = execResult.get("rowsRead") == null ? successCount + failCount : asInt(execResult.get("rowsRead"));
            int batchCount = asInt(execResult.get("batchCount"));
            boolean canceled = Boolean.TRUE.equals(execResult.get("canceled"));
            String wmTo = asString(execResult.get("wmTo"));
            // 上限卡在同一水位值上：引擎已放弃推进，这里按失败上报，避免"成功但位置不动"看起来像正常
            boolean wmStuck = Boolean.TRUE.equals(execResult.get("wmStuck"));
            boolean hasWm = StringUtils.isNotEmpty(request.getWmColumn());
            // 文本水位可能算出超过列宽的值：严格模式落库报 Data too long(数据已写入、位置不动)，
            // 非严格模式被截断后边界行每轮重读——两种都不能当成功推进，统一拦截并按失败上报
            boolean wmTooLong = hasWm && wmValueTooLong(wmTo);

            // 行级留痕：批次日志在取数前就落库了(有 id)，未命中的行按批次挂到 dat_run_error 供下钻
            if (!request.getRowErrors().isEmpty())
            {
                sysDataMappingLogService.insertRunErrors(runId, request.getRowErrors());
            }

            result.setSuccess(!canceled && !wmStuck && !wmTooLong);
            result.setSuccessCount(successCount);
            result.setFailCount(failCount);
            result.setRunId(runId);
            result.setRowsRead(rowsRead);
            result.setBatchCount(batchCount);
            result.setWmTo(wmTo);
            boolean cappedRun = mapping.getMaxRowsPerRun() != null && mapping.getMaxRowsPerRun() > 0;
            String msg = asString(execResult.get("message"));
            if (StringUtils.isEmpty(msg))
            {
                msg = "执行完成";
            }
            if (hasWm)
            {
                if (wmTooLong)
                {
                    msg += "；本次同步位置值 " + wmTo.length() + " 字符，超过水位列上限 " + WM_VALUE_MAX_LEN
                            + " 字符，未推进水位，下次执行会重搬本段；请改用较短的唯一列/短编码，或进一步扩展水位列宽";
                }
                else
                {
                    msg += canceled || failCount > 0
                            ? "；同步位置仍停在 " + (StringUtils.isNotEmpty(request.getWmFrom()) ? request.getWmFrom() : "(未设置)") + "，下次执行会重搬本段"
                            : (wmStuck
                                    ? "；单次上限截在同一同步位置值的行中间，水位没有推进(下轮仍是同一批)，请调大单次上限或改用唯一的递增列"
                                    : (wmTo == null ? (skippedCount > 0
                                    ? "；本次没有可写入的新行(跳过 " + skippedCount + " 行)，同步位置不变"
                                    : "；本次无新数据，同步位置不变")
                                    : ("INCR".equals(request.getSyncMode()) ? "；已同步至 " + wmTo
                                            : (forceFull ? "；本次全量重跑已把同步位置记到 " + wmTo + "，下次增量从此起点续跑"
                                                    : "；本次记录同步位置 " + wmTo + "，切增量后可直接从此起点续跑"))));
                }
            }
            else if (cappedRun && StringUtils.isNotEmpty(mapping.getWmColumn()) && !canceled)
            {
                // 设了单次上限的全量取数不登记水位列(见 applySyncStrategy)，上面三条分支一条都不走：
                // 用户只看到"跑成功而同步位置没动"。这里把原因和出路一起说明白，尤其别让人以为重跑会接着搬。
                boolean truncated = Boolean.TRUE.equals(execResult.get("truncated"));
                msg += "；本次设了单次上限 " + mapping.getMaxRowsPerRun() + " 行，全量取数不记同步位置(仍停在 "
                        + (StringUtils.isNotEmpty(mapping.getWmCurrent()) ? mapping.getWmCurrent() : "(未设置)") + ")。"
                        + (truncated
                                ? "上限截的是按第一列排序的前 " + mapping.getMaxRowsPerRun() + " 行，重跑还是同一批；要搬完请把单次上限设为 0(不限)"
                                : "本次读到 " + rowsRead + " 行没触顶，但因设了上限仍不记位置；要搬完并记位置请把上限设为 0(不限)");
            }
            result.setMessage(msg);

            execLog.setRowsRead(rowsRead);
            execLog.setBatchCount(batchCount);
            // 日志的水位列同是 varchar(255)：超长只存截断预览，完整长度写在 error_msg 里，避免回写日志再报错
            execLog.setWmTo(wmLogValue(wmTo));
            execLog.setSuccessCount(successCount);
            execLog.setWrittenCount(writtenCount);
            execLog.setFailCount(failCount);
            // 跳过行单列一计：未命中是主数据缺失，不是写坏，不能混进 fail_count 让水位规则误判
            execLog.setSkippedCount(skippedCount);
            execLog.setTotalCount(successCount + failCount);
            if (canceled)
            {
                execLog.setStatus("3");
                execLog.setPhase("CANCELED");
                execLog.setErrorMsg("已取消：提交" + batchCount + "批/" + successCount + "行，同步位置未更新");
            }
            else if (failCount > 0 || wmStuck || wmTooLong)
            {
                execLog.setStatus("1");
                execLog.setPhase("FAILED");
                Object errs = execResult.get("errors");
                String detail = null;
                if (errs instanceof List)
                {
                    List<?> el = (List<?>) errs;
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < el.size() && i < 5; i++)
                    {
                        if (i > 0) sb.append(" | ");
                        sb.append(String.valueOf(el.get(i)));
                    }
                    detail = sb.toString();
                }
                String em;
                if (failCount > 0)
                {
                    em = "失败" + failCount + "条" + (StringUtils.isNotEmpty(detail) ? ": " + detail : "");
                    if (wmTooLong)
                    {
                        em += "；同步位置值 " + wmTo.length() + " 字符超过上限 " + WM_VALUE_MAX_LEN + "，本次未推进水位";
                    }
                }
                else if (wmTooLong)
                {
                    em = "同步位置值过长(" + wmTo.length() + " 字符)：水位列最多保存 " + WM_VALUE_MAX_LEN
                            + " 字符，本次未推进水位；请改用较短的唯一列/短编码，或进一步扩展水位列宽";
                }
                else
                {
                    em = "水位无法推进：边界同值行可能被截断且该列无法退格(文本类型或该值无法解析)，请调大单次上限或改用唯一的递增列";
                }
                execLog.setErrorMsg(em.length() > 1000 ? em.substring(0, 1000) : em);
            }
            else
            {
                execLog.setStatus("0");
                execLog.setPhase("DONE");
                if (skippedCount > 0)
                {
                    // 零失败但有跳过：状态仍是成功(写进去的行都对)，但日志页要说清少搬了几行、为什么
                    String first = request.getRowErrors().isEmpty() ? null : request.getRowErrors().get(0).errorMsg;
                    String skipReason = OrgSyncTargets.isManaged(mapping.getTargetTable()) ? "目标组织不存在或已删除" : "反查未命中";
                    String em = "跳过" + skippedCount + "行(" + skipReason + ")"
                            + (StringUtils.isNotEmpty(first) ? "，首条: " + first : "");
                    execLog.setErrorMsg(em.length() > 1000 ? em.substring(0, 1000) : em);
                }
                // 水位推进：整批零失败才敢前进，宁可下次多读也不能漏；超列宽的值落不了库，不能推进
                if (hasWm && !wmTooLong && StringUtils.isNotEmpty(wmTo))
                {
                    advanceWatermark(id, wmTo);
                }
            }
            progress.setWmTo(wmTo);
        }
        catch (Exception e)
        {
            log.error("字段映射执行失败: mappingId={}", id, e);
            result.setSuccess(false);
            result.setMessage("执行失败: " + e.getMessage());

            // 中断前已提交的批次是真的写进去了：计数一律取引擎最后一次进度回报(只在提交后回报)，
            // 写 0 会把日志页上一轮 flushProgress 写好的真实数字抹掉，看起来像"失败且一行没动"
            int committed = progress.getSuccessCount();
            int failed = progress.getFailCount();
            execLog.setSuccessCount(committed);
            execLog.setWrittenCount(committed);
            execLog.setFailCount(failed);
            execLog.setTotalCount(committed + failed);
            execLog.setRowsRead(progress.getRowsRead());
            execLog.setBatchCount(progress.getBatchCount());
            result.setSuccessCount(committed);
            result.setFailCount(failed);
            result.setRowsRead(progress.getRowsRead());
            result.setBatchCount(progress.getBatchCount());
            execLog.setStatus("1");
            execLog.setPhase("FAILED");
            String em = String.valueOf(e.getMessage());
            execLog.setErrorMsg(em.length() > 1000 ? em.substring(0, 1000) : em);
        }
        finally
        {
            long endTime = System.currentTimeMillis();
            execLog.setEndTime(new Date());
            execLog.setExecuteTime(endTime - startTime);
            // 保存/回写执行日志
            try
            {
                if (logPersisted)
                {
                    sysDataMappingLogService.updateDispatchLog(execLog);
                }
                else
                {
                    sysDataMappingLogService.insertDispatchLog(execLog);
                }
            }
            catch (Exception e)
            {
                log.error("保存执行日志失败: mappingId={}, runId={}", id, runId, e);
            }
            progress.setStatus(execLog.getStatus());
            progress.setPhase(execLog.getPhase());
            progress.setRowsRead(nz(execLog.getRowsRead()));
            progress.setSuccessCount(nz(execLog.getSuccessCount()));
            progress.setFailCount(nz(execLog.getFailCount()));
            progress.setBatchCount(nz(execLog.getBatchCount()));
            progress.setEndTime(execLog.getEndTime());
            progress.setMessage(result.getMessage());
            progress.setExpireAt(System.currentTimeMillis() + PROGRESS_RETAIN_MS);
            evictExpiredRuns();
            DistributedLockUtils.unlock(runLockKey, runLockToken);
        }

        return result;
    }

    /** 把引擎回传的进度快照刷进内存进度对象 */
    private void applyProgress(DispatchRunProgress progress, MappingProgressInfo p)
    {
        if (progress == null || p == null)
        {
            return;
        }
        progress.setPhase(p.getPhase());
        progress.setRowsRead(p.getRowsRead());
        progress.setSuccessCount(p.getRowsWritten());
        progress.setFailCount(p.getFailCount());
        progress.setBatchCount(p.getBatchCount());
        progress.setTotalRows(p.getTotalRows());
        progress.setWmTo(p.getCurrentWm());
    }

    /** 只回写进度相关列，避免覆盖其他字段 */
    private void flushProgress(Long runId, MappingProgressInfo p)
    {
        try
        {
            DispatchLog patch = new DispatchLog();
            patch.setId(runId);
            patch.setRowsRead(p.getRowsRead());
            patch.setSuccessCount(p.getRowsWritten());
            patch.setWrittenCount(p.getRowsWritten());
            patch.setFailCount(p.getFailCount());
            patch.setBatchCount(p.getBatchCount());
            patch.setPhase(p.getPhase());
            sysDataMappingLogService.updateDispatchLog(patch);
        }
        catch (Exception e)
        {
            log.warn("进度回写失败 runId={}", runId, e);
        }
    }

    @Override
    public TransformResult dryRunFieldMapping(Long id)
    {
        DispatchInfo mapping = selectDispatchInfoById(id);
        if (mapping == null)
        {
            throw new ServiceException("字段映射配置不存在");
        }

        TransformResult result = new TransformResult();
        try
        {
            List<FieldRuleDTO> rules = parseFieldRules(mapping.getFieldRules());

            // 与真实执行同一套两端匹配键推导，保证试跑结论与实跑一致
            applyKeyFromPrimaryRule(mapping);
            String effectiveSourceOutKey = mapping.getSourceOutKey();

            final Map<Long, DispatchFunction> functionMap = loadFunctionMap();

            DataMappingRequest request = new DataMappingRequest();
            resolveSource(mapping, request);
            request.setTargetSourceName(mapping.getTargetSourceName());
            request.setTargetDatabase(mapping.getTargetDatabase());
            request.setTargetTable(mapping.getTargetTable());
            request.setOperationType(mapping.getOperationType());
            request.setUpdateKey(mapping.getUpdateKey());
            request.setSourceOutKey(effectiveSourceOutKey);
            request.setOperatorId(resolveOperatorId(null, mapping));
            // 试跑与实跑共用一套行转换上下文：反查在试跑里也真跑一遍，否则未命中的行要到实跑才看得见
            final TransformCtx transformCtx = newTransformCtx(rules, functionMap, mapping, request);
            request.setRowTransformer(row -> transformRow(row, transformCtx));
            request.setDryRun(true);

            // 试跑同样套用同步策略：增量配置下只统计水位之后的行，避免"试跑说 8 万行、实跑只搬 12 行"。
            // 策略本身配错(比如增量没选水位列)时也继续跑完结构校验，把问题一起摊给前端。
            List<String> strategyErrors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            try
            {
                applySyncStrategy(mapping, request, false);
            }
            catch (ServiceException se)
            {
                strategyErrors.add(se.getMessage());
            }
            // 目标列留空/重复：保存时已拦一次，历史配置或绕过保存的入口在这里再兜一道
            try
            {
                List<String> badTarget = malformedRuleTargetColumns(mapping);
                if (!badTarget.isEmpty())
                {
                    strategyErrors.add("「字段映射与函数」配置有误: " + String.join("; ", badTarget));
                }
            }
            catch (Exception ignore)
            {
                // JSON 解析失败会在后面 executeDataMapping 里报出来，此处不重复
                log.warn("[字段映射] 试跑校验解析字段规则失败(调度 {})", mapping.getId(), ignore);
            }
            // 必填列没人映射：试跑不写库，所以不拦流程，但「实跑必整批 1364」要在试跑结果里先摊出来
            try
            {
                List<String> missingRequired = missingTargetRequiredColumns(mapping);
                if (!missingRequired.isEmpty())
                {
                    strategyErrors.add("目标表 " + mapping.getTargetTable()
                            + " 这些列 NOT NULL 且无默认值、库和引擎都不自填，但映射里没有: "
                            + String.join(", ", missingRequired)
                            + "（实跑会整批失败：Field '…' doesn't have a default value）");
                }
            }
            catch (Exception ignore)
            {
                // 同上：元数据取不到就不报，判不了不等于有问题
                log.warn("[字段映射] 试跑校验读取目标表必填列失败(调度 {})", mapping.getId(), ignore);
            }
            // 源字段名写错不会报错、只会静默把目标列写成空值：试跑阶段就当错误摊出来，实跑前能改
            // 同一份源列清单反着再用一次：源端有、目标表也有同名列、映射却没引用 ⇒ 只提示，不判失败
            Set<String> sourceCols = null;
            try
            {
                sourceCols = sourceColumnNames(mapping);
                List<String> missingSrc = missingRuleSourceColumns(mapping, sourceCols);
                if (!missingSrc.isEmpty())
                {
                    strategyErrors.add("「字段映射与函数」里这些源字段在取数结果中不存在，对应目标列会被写成空值: "
                            + String.join(", ", missingSrc));
                }
            }
            catch (Exception ignore)
            {
                // 源列信息拿不到(离线/超时)不影响试跑其余校验
                log.warn("[字段映射] 试跑校验读取源列信息失败(调度 {})", mapping.getId(), ignore);
            }
            try
            {
                List<String> unmapped = unmappedProjectedColumns(mapping, sourceCols);
                if (!unmapped.isEmpty())
                {
                    warnings.add("取数结果里这些列目标表有同名列、但「字段映射与函数」里没有一条引用它们，"
                            + "同步后这些列保持库里现值/默认值: " + String.join(", ", unmapped)
                            + "（确定不搬可以忽略；该列在源端有值且目标表要用，就得补映射）");
                }
            }
            catch (Exception ignore)
            {
                // 目标表元数据取不到就跳过这条提示
                log.warn("[字段映射] 试跑校验读取目标表列信息失败(调度 {})", mapping.getId(), ignore);
            }
            // 封顶的全量不登记水位列(见 applySyncStrategy)，所以"跑完而同步位置不动"是设计；
            // 但按第一列截断的前 N 行重跑还是同一批，这一条用户必须知道——只提示，不判失败。
            String dryMode = StringUtils.isNotEmpty(mapping.getSyncMode()) ? mapping.getSyncMode().toUpperCase() : "FULL";
            if (!"INCR".equals(dryMode) && mapping.getMaxRowsPerRun() != null && mapping.getMaxRowsPerRun() > 0
                    && StringUtils.isNotEmpty(mapping.getWmColumn()))
            {
                warnings.add("本调度设了单次上限 " + mapping.getMaxRowsPerRun()
                        + " 行且用的是全量取数：达到上限时按第一列排序截断，跑完不记同步位置，"
                        + "重跑仍是同一批前 N 行、搬不到后面的数据。要整表搬完请把单次上限设为 0(不限)，或改用增量同步");
            }
            result.setWmFrom(request.getWmFrom());

            Map<String, Object> plan = sqlExecutorService.executeDataMapping(request);

            Object errs = plan.get("errors");
            boolean hasErrors = !strategyErrors.isEmpty() || (errs instanceof List && !((List<?>) errs).isEmpty());
            result.setSuccess(!hasErrors);
            String msg = asString(plan.get("message"));
            String dryMsg = StringUtils.isNotEmpty(msg) ? msg : "试跑完成";
            if (StringUtils.isNotEmpty(request.getWmFrom()))
            {
                dryMsg += "（增量：仅统计 " + request.getWmFrom() + " 之后的新数据）";
            }
            if (StringUtils.isNotEmpty(request.getFilterExpr()))
            {
                dryMsg += "（取数条件：" + request.getFilterExpr() + "）";
            }
            if (!warnings.isEmpty())
            {
                dryMsg += "（提示：" + String.join("；", warnings) + "）";
            }
            if (!strategyErrors.isEmpty())
            {
                dryMsg = String.join("；", strategyErrors) + "；" + dryMsg;
            }
            result.setMessage(dryMsg);
            result.setPlan(plan);
            result.setWarnings(warnings);
            List<String> allErrors = new ArrayList<>(strategyErrors);
            if (errs instanceof List)
            {
                allErrors.addAll(((List<?>) errs).stream().map(String::valueOf).collect(java.util.stream.Collectors.toList()));
            }
            result.setErrors(allErrors);
        }
        catch (Exception e)
        {
            log.error("字段映射试跑失败: mappingId={}", id, e);
            result.setSuccess(false);
            result.setMessage("试跑失败: " + e.getMessage());
        }
        return result;
    }

    @Override
    public TransformResult previewFieldMapping(TransformRequest request)
    {
        TransformResult result = new TransformResult();
        try
        {
            List<FieldRuleDTO> rules;
            DispatchInfo mapping = null;
            if (request.getMappingId() != null)
            {
                mapping = selectDispatchInfoById(request.getMappingId());
                if (mapping == null)
                {
                    throw new ServiceException("字段映射配置不存在");
                }
                rules = parseFieldRules(mapping.getFieldRules());
            }
            else if (request.getRules() != null)
            {
                // 向导未保存时的临时预览：直接使用传入的字段规则
                rules = request.getRules();
            }
            else
            {
                throw new ServiceException("缺少映射配置或字段规则");
            }

            Map<Long, DispatchFunction> functionMap = loadFunctionMap();
            List<Map<String, Object>> previewData = new ArrayList<>();
            if (request.getSourceData() != null)
            {
                // 预览没有批次日志，request 传 null：反查未命中的行直接不显示，不落成错误明细
                final TransformCtx ctx = newTransformCtx(rules, functionMap, mapping, null);
                Map<String, Object> transformed = transformRow(request.getSourceData(), ctx);
                if (transformed != null)
                {
                    previewData.add(transformed);
                }
            }

            result.setSuccess(true);
            result.setPreviewData(previewData);
            result.setMessage("预览成功");
        }
        catch (Exception e)
        {
            log.error("字段映射预览失败: mappingId={}", request == null ? null : request.getMappingId(), e);
            result.setSuccess(false);
            result.setMessage("预览失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<DispatchInfo> buildQueryWrapper(DispatchInfo sysFieldMapping)
    {
        LambdaQueryWrapper<DispatchInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(sysFieldMapping.getName()), DispatchInfo::getName, sysFieldMapping.getName());
        wrapper.eq(sysFieldMapping.getGroupId() != null, DispatchInfo::getGroupId, sysFieldMapping.getGroupId());
        wrapper.eq(StringUtils.isNotEmpty(sysFieldMapping.getSourceName()), DispatchInfo::getSourceName, sysFieldMapping.getSourceName());
        wrapper.eq(StringUtils.isNotEmpty(sysFieldMapping.getTargetSourceName()), DispatchInfo::getTargetSourceName, sysFieldMapping.getTargetSourceName());
        wrapper.eq(StringUtils.isNotEmpty(sysFieldMapping.getStatus()), DispatchInfo::getStatus, sysFieldMapping.getStatus());
        wrapper.orderByAsc(DispatchInfo::getId);
        return wrapper;
    }

    /**
     * 解析字段规则JSON
     */
    private List<FieldRuleDTO> parseFieldRules(String fieldRulesJson)
    {
        try
        {
            return objectMapper.readValue(fieldRulesJson, new TypeReference<List<FieldRuleDTO>>() {});
        }
        catch (Exception e)
        {
            throw new ServiceException("字段规则JSON解析失败: " + e.getMessage());
        }
    }

    /**
     * 转换单行数据
     */
    /**
     * 源行取列值(大小写不敏感)。
     *
     * <p>保存/试跑时核对源字段用的是 toLowerCase 比较，运行期却按精确键名取值——两边规则不一致，
     * 结果是 `Mat_No` 这种写法校验通过、取数全空。ERP 列名(FA130 的 PART/c_code)本就大小写混用，
     * 视图别名也不保证与配置一致，这里统一到不区分大小写。</p>
     */
    private Object srcVal(Map<String, Object> sourceRow, String column)
    {
        if (sourceRow == null || column == null) return null;
        if (sourceRow.containsKey(column)) return sourceRow.get(column);
        for (Map.Entry<String, Object> e : sourceRow.entrySet())
        {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(column)) return e.getValue();
        }
        return null;
    }

    /** 处理函数类型值：目标库反查(dat_field_function.func_type 新增取值) */
    private static final String FUNC_LOOKUP = "LOOKUP";

    /** LOOKUP 未命中的哨兵值：「反查不到」与「查回来是空」必须分得开，否则又会静默写空值 */
    private static final Object LOOKUP_MISS = new Object();

    /**
     * 一趟行转换的上下文。
     *
     * <p>rules/functionMap 是配置；lookups 是本次运行的反查器，缓存作用域=单批次，
     * 不跨批次(否则同批刚写入的行读不到，第二轮会插重复)；request 是回写通道，
     * 把丢弃原因带回引擎落 dat_run_error。</p>
     */
    private static final class TransformCtx
    {
        List<FieldRuleDTO> rules = Collections.emptyList();
        Map<Long, DispatchFunction> functionMap = Collections.emptyMap();
        Map<Long, TargetLookupResolver> lookups = Collections.emptyMap();
        DataMappingRequest request;
        /** 行定位串取这几列的值(源端判重键优先，退到目标判重键) */
        List<String> keyCols = Collections.emptyList();
        /** 最近一次反查未命中的原因(库里原话，不改写) */
        String missReason;
    }

    /**
     * 组装行转换上下文，顺带把这条调度单用到的 LOOKUP 反查器建好。
     *
     * @param mapping 调度单；null = 向导里未保存的临时预览，没有目标数据源，LOOKUP 用不了
     * @param request 本次映射请求；null 同上(预览不落 dat_run_error)
     */
    private TransformCtx newTransformCtx(List<FieldRuleDTO> rules, Map<Long, DispatchFunction> functionMap,
                                        DispatchInfo mapping, DataMappingRequest request)
    {
        TransformCtx ctx = new TransformCtx();
        ctx.rules = rules == null ? Collections.<FieldRuleDTO>emptyList() : rules;
        ctx.functionMap = functionMap == null ? Collections.<Long, DispatchFunction>emptyMap() : functionMap;
        ctx.request = request;
        List<Long> used = new ArrayList<>();
        for (FieldRuleDTO r : ctx.rules)
        {
            DispatchFunction f = r.getFunctionId() == null ? null : ctx.functionMap.get(r.getFunctionId());
            if (f != null && FUNC_LOOKUP.equalsIgnoreCase(f.getFuncType()))
            {
                used.add(f.getId());
            }
        }
        if (used.isEmpty())
        {
            return ctx;
        }
        if (mapping == null)
        {
            throw new ServiceException("LOOKUP(目标库反查)要用目标数据源连接，未保存的字段规则请保存后再预览");
        }
        Map<Long, TargetLookupResolver> resolvers = new HashMap<>();
        for (Long fid : used)
        {
            DispatchFunction f = ctx.functionMap.get(fid);
            TargetLookupResolver.Spec spec;
            try
            {
                spec = TargetLookupResolver.parse(f.getExpression());
            }
            catch (ServiceException e)
            {
                throw new ServiceException("处理函数「" + f.getName() + "」的 LOOKUP 表达式不可用: " + e.getMessage());
            }
            resolvers.put(fid, new TargetLookupResolver(sqlExecutorService,
                    mapping.getTargetSourceName(), mapping.getTargetDatabase(), spec));
        }
        ctx.lookups = resolvers;
        ctx.keyCols = DispatchSqlExecutorService.splitKeys(StringUtils.isNotEmpty(mapping.getSourceOutKey())
                ? mapping.getSourceOutKey() : mapping.getUpdateKey());
        return ctx;
    }

    /** 行定位串：判重键列值按 | 拼；没配判重键(纯 INSERT)就退到源行前两列的 列=值，保证这一行找得回来 */
    private String rowKeyOf(Map<String, Object> sourceRow, TransformCtx ctx)
    {
        StringJoiner joiner = new StringJoiner("|");
        for (String c : ctx.keyCols)
        {
            Object v = srcVal(sourceRow, c);
            joiner.add(v == null ? "" : String.valueOf(v));
        }
        if (joiner.length() == 0 && sourceRow != null)
        {
            int i = 0;
            for (Map.Entry<String, Object> e : sourceRow.entrySet())
            {
                if (i++ >= 2)
                {
                    break;
                }
                joiner.add(e.getKey() + "=" + e.getValue());
            }
        }
        String key = joiner.length() == 0 ? "-" : joiner.toString();
        return key.length() <= 255 ? key : key.substring(0, 255);
    }

    /** 出错列快照 JSON：只放目标列 + 这条 LOOKUP 的占位列，单值截 200 字符，不整行搬运 */
    private String lookupSnapshot(FieldRuleDTO rule, Map<String, Object> sourceRow, TargetLookupResolver.Spec spec)
    {
        StringBuilder sb = new StringBuilder("{");
        appendSnap(sb, "target_column", rule == null ? null : rule.getTargetField());
        if (spec != null)
        {
            for (String c : spec.placeholders)
            {
                appendSnap(sb, "src." + c, srcVal(sourceRow, c));
            }
        }
        sb.setLength(Math.max(sb.length() - 1, 1));
        return sb.append('}').toString();
    }

    private void appendSnap(StringBuilder sb, String key, Object value)
    {
        String v = value == null ? "" : String.valueOf(value);
        if (v.length() > 200)
        {
            v = v.substring(0, 200);
        }
        sb.append(jsonQuote(key)).append(':').append(jsonQuote(v)).append(',');
    }

    private String jsonQuote(String v)
    {
        StringBuilder out = new StringBuilder(v.length() + 2).append('"');
        for (int i = 0; i < v.length(); i++)
        {
            char c = v.charAt(i);
            switch (c)
            {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20)
                    {
                        out.append(String.format("\\u%04x", (int) c));
                    }
                    else
                    {
                        out.append(c);
                    }
            }
        }
        return out.append('"').toString();
    }

    private Map<String, Object> transformRow(Map<String, Object> sourceRow, TransformCtx ctx)
    {
        Map<String, Object> result = new LinkedHashMap<>();

        for (FieldRuleDTO rule : ctx.rules)
        {
            Object value = srcVal(sourceRow, rule.getSourceField());
            String operationType = rule.getOperationType() != null ? rule.getOperationType() : "NONE";

            switch (operationType)
            {
                case "TRANSFORM":
                    value = applyTransform(value, rule.getTransformRule());
                    break;
                case "FORMULA":
                    value = applyFormula(value, rule.getTransformRule(), sourceRow);
                    break;
                case "MAPPING":
                    value = applyMapping(value, rule.getMappingConfig());
                    break;
                case "FUNCTION":
                {
                    Object fnValue = applyFunction(value, rule, sourceRow, ctx);
                    if (fnValue == LOOKUP_MISS)
                    {
                        // 反查不到 = 这行的外键无处可指。写进去就是一行指向 0/空串的脏数据，
                        // 所以丢整行并留痕(引擎计 skippedCount，水位不越过这一行)。
                        if (ctx.request != null)
                        {
                            TargetLookupResolver missed = ctx.lookups.get(rule.getFunctionId());
                            ctx.request.dropRow(DispatchRunError.TYPE_LOOKUP_MISS, rowKeyOf(sourceRow, ctx),
                                    ctx.missReason, lookupSnapshot(rule, sourceRow, missed == null ? null : missed.spec()));
                        }
                        return null;
                    }
                    value = fnValue;
                    break;
                }
                default:
                    // NONE: 直接使用原值
                    break;
            }

            if (StringUtils.isEmpty(rule.getTargetField()))
            {
                // 目标列留空(保存已拦，这里是历史配置的兜底)：拼出 `INSERT INTO t (null, ...)` 只会逐行报错
                continue;
            }
            result.put(rule.getTargetField(), value);
        }

        return result;
    }

    /**
     * 一次性加载启用中的函数，构建 id->函数 映射(运行时按 functionId 求值)
     */
    private Map<Long, DispatchFunction> loadFunctionMap()
    {
        Map<Long, DispatchFunction> map = new HashMap<>();
        try
        {
            for (DispatchFunction f : diFieldFunctionService.selectEnabledFunctionList())
            {
                map.put(f.getId(), f);
            }
        }
        catch (Exception e)
        {
            // 返回空映射会让所有 FUNCTION 规则按原值透传、整轮报成功——宁可失败也不写错数据
            throw new ServiceException("加载字段处理函数库失败: " + e.getMessage());
        }
        return map;
    }

    /**
     * 按 sourceType 解析源查询，写入 DataMappingRequest 的源信息。
     * SQLDEV->取视图保存的 SQL；SOURCE/STANDARD->基于冷存的数据源名+表名拼 SELECT *。
     */
    private void resolveSource(DispatchInfo mapping, DataMappingRequest request)
    {
        String type = normalizeSourceType(mapping.getSourceType());
        if ("SQLDEV".equals(type))
        {
            DispatchSqlView view = mapping.getSourceViewId() == null ? null : diSqlViewService.selectDispatchSqlViewById(mapping.getSourceViewId());
            if (view == null || StringUtils.isEmpty(view.getSqlContent()))
            {
                throw new ServiceException("源SQL视图不存在或未配置SQL");
            }
            request.setSourceName(StringUtils.isNotEmpty(mapping.getSourceName()) ? mapping.getSourceName() : view.getSourceName());
            request.setSourceDatabase(StringUtils.isNotEmpty(mapping.getSourceDatabase()) ? mapping.getSourceDatabase() : view.getDatabaseName());
            request.setSourceSql(view.getSqlContent());
            return;
        }
        // SOURCE / STANDARD：都是物理表，基于冷存字段取数
        if (StringUtils.isEmpty(mapping.getSourceTable()))
        {
            throw new ServiceException("未选择源表");
        }
        request.setSourceName(mapping.getSourceName());
        request.setSourceDatabase(mapping.getSourceDatabase());
        // 取数条件不在这里拼字符串：统一交给引擎按"源查询结果"包派生表，
        // 这样数据源整表与数据开发 SQL 视图的过滤语义完全一致
        StringBuilder sql = new StringBuilder("SELECT * FROM ").append(mapping.getSourceTable());
        request.setSourceSql(sql.toString());
    }

    /** 归一源类型：旧 TABLE->STANDARD, VIEW->SQLDEV；null 默认 SOURCE */
    private String normalizeSourceType(String raw)
    {
        if (StringUtils.isEmpty(raw)) return "SOURCE";
        String u = raw.toUpperCase();
        if ("TABLE".equals(u)) return "STANDARD";
        if ("VIEW".equals(u)) return "SQLDEV";
        return u;
    }

    /**
     * 应用字段处理函数：
     * LOOKUP 走目标库反查；BUILTIN 走内置 applyTransform(funcCode)；EXPRESSION 走表达式求值。
     */
    private Object applyFunction(Object value, FieldRuleDTO rule, Map<String, Object> sourceRow, TransformCtx ctx)
    {
        if (rule.getFunctionId() == null)
        {
            return value;
        }
        DispatchFunction func = ctx.functionMap != null ? ctx.functionMap.get(rule.getFunctionId()) : diFieldFunctionService.selectDispatchFunctionById(rule.getFunctionId());
        if (func == null)
        {
            // 函数被停用/删除后规则仍在引用：原值透传会写错数据且整轮报成功，必须显式失败
            throw new ServiceException("处理函数不存在或已停用(函数ID " + rule.getFunctionId() + ")，字段 "
                    + rule.getTargetField() + " 无法完成转换");
        }
        if (FUNC_LOOKUP.equalsIgnoreCase(func.getFuncType()))
        {
            return applyLookup(rule, sourceRow, ctx, func);
        }
        if ("EXPRESSION".equalsIgnoreCase(func.getFuncType()))
        {
            return evalExpression(func.getExpression(), value, sourceRow);
        }
        // 默认 BUILTIN：按函数编码映射到内置规则
        return applyTransform(value, func.getCode());
    }

    /**
     * LOOKUP 取值：占位符按源行取值、绑参数送目标库，命中即用查回来的值(当前字段原值不参与)。
     *
     * <p>未命中返回 {@link #LOOKUP_MISS} 而不是 null——null 在这里的含义是「查到了但值是空」，
     * 混用会让丢行与写空值分不清。原因由解析器给库里原话，本层不改写。</p>
     */
    private Object applyLookup(FieldRuleDTO rule, Map<String, Object> sourceRow, TransformCtx ctx, DispatchFunction func)
    {
        TargetLookupResolver resolver = ctx.lookups == null ? null : ctx.lookups.get(func.getId());
        if (resolver == null)
        {
            ctx.missReason = "LOOKUP 函数「" + func.getName() + "」已停用或不在函数库，字段 "
                    + rule.getTargetField() + " 无从反查";
            return LOOKUP_MISS;
        }
        Object hit = resolver.lookup(sourceRow);
        if (hit == null)
        {
            ctx.missReason = StringUtils.isNotEmpty(resolver.lastMissReason())
                    ? resolver.lastMissReason()
                    : ("目标库 " + resolver.spec().table + " 反查不到 " + resolver.spec().valueColumn);
            return LOOKUP_MISS;
        }
        return hit;
    }

    /**
     * 表达式求值：将 {字段}/{VALUE} 占位符换为可识别标识后，复用 applyFormula 的函数解析。
     * {VALUE} 代表当前字段值，{列名} 代表同行其他字段。
     */
    private Object evalExpression(String expression, Object value, Map<String, Object> sourceRow)
    {
        if (StringUtils.isEmpty(expression)) return value;
        Map<String, Object> ctx = new LinkedHashMap<>(sourceRow != null ? sourceRow : new HashMap<>());
        ctx.put("__VALUE__", value);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{([^}]+)\\}").matcher(expression);
        StringBuffer sb = new StringBuffer();
        while (m.find())
        {
            String token = m.group(1).trim();
            String repl = "VALUE".equalsIgnoreCase(token) ? "__VALUE__" : token;
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(repl));
        }
        m.appendTail(sb);
        return applyFormula(value, sb.toString(), ctx);
    }

    /**
     * 应用转换规则
     */
    private Object applyTransform(Object value, String rule)
    {
        if (value == null) return null;
        String strValue = String.valueOf(value);

        if (rule == null) return value;

        switch (rule.toUpperCase())
        {
            case "UPPERCASE":
                return strValue.toUpperCase();
            case "LOWERCASE":
                return strValue.toLowerCase();
            case "TRIM":
                return strValue.trim();
            case "REPLACE_SPACE":
                return strValue.replaceAll("\\s+", "_");
            case "REMOVE_SPACE":
                return strValue.replaceAll("\\s+", "");
            case "TO_NUMBER":
                try { return Double.parseDouble(strValue); }
                catch (NumberFormatException e) { return value; }
            case "TO_INTEGER":
                try { return Integer.parseInt(strValue.trim()); }
                catch (NumberFormatException e) { return value; }
            case "TO_BOOLEAN":
                return "1".equals(strValue) || "true".equalsIgnoreCase(strValue) || "Y".equalsIgnoreCase(strValue);
            case "DATE_FORMAT":
                // 简单日期格式化：yyyy-MM-dd -> yyyy/MM/dd
                return strValue.replaceAll("-", "/");
            case "PREFIX":
                return "PREFIX_" + strValue;
            case "SUFFIX":
                return strValue + "_SUFFIX";
            case "MD5":
                try
                {
                    java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
                    byte[] digest = md.digest(strValue.getBytes());
                    StringBuilder sb = new StringBuilder();
                    for (byte b : digest) sb.append(String.format("%02x", b));
                    return sb.toString();
                }
                catch (Exception e)
                {
                    log.warn("MD5 计算失败，按原值返回: algorithm=MD5", e);
                    return value;
                }
            default:
                return value;
        }
    }

    /**
     * 应用函数公式
     */
    private Object applyFormula(Object value, String formula, Map<String, Object> sourceRow)
    {
        if (formula == null || formula.isEmpty()) return value;

        // 简单的函数公式解析
        String upperFormula = formula.toUpperCase();
        if (upperFormula.startsWith("UPPER("))
        {
            return value != null ? String.valueOf(value).toUpperCase() : null;
        }
        else if (upperFormula.startsWith("LOWER("))
        {
            return value != null ? String.valueOf(value).toLowerCase() : null;
        }
        else if (upperFormula.startsWith("TRIM("))
        {
            return value != null ? String.valueOf(value).trim() : null;
        }
        else if (upperFormula.startsWith("CONCAT("))
        {
            // CONCAT(field1, field2) - 简单拼接
            String args = formula.substring(7, formula.length() - 1);
            String[] fields = args.split(",");
            StringBuilder sb = new StringBuilder();
            for (String field : fields)
            {
                Object fieldValue = srcVal(sourceRow, field.trim());
                if (fieldValue != null) sb.append(fieldValue);
            }
            return sb.toString();
        }
        else if (upperFormula.startsWith("SUBSTR(") || upperFormula.startsWith("SUBSTRING("))
        {
            // SUBSTR(field, start, length)
            String funcName = upperFormula.startsWith("SUBSTR(") ? "SUBSTR(" : "SUBSTRING(";
            String args = formula.substring(funcName.length(), formula.length() - 1);
            String[] parts = args.split(",");
            if (value != null && parts.length >= 3)
            {
                try
                {
                    int start = Integer.parseInt(parts[1].trim()) - 1;
                    int length = Integer.parseInt(parts[2].trim());
                    String str = String.valueOf(value);
                    if (start >= 0 && start < str.length())
                    {
                        return str.substring(start, Math.min(start + length, str.length()));
                    }
                }
                catch (NumberFormatException e)
                {
                    log.warn("SUBSTR 参数解析失败，按原值透传: formula={}", formula, e);
                }
            }
            return value;
        }
        else if (upperFormula.startsWith("IF("))
        {
            // IF(condition, trueValue, falseValue) - 简化版
            String args = formula.substring(3, formula.length() - 1);
            String[] parts = args.split(",", 3);
            if (parts.length == 3)
            {
                String condition = parts[0].trim();
                String trueValue = parts[1].trim().replace("'", "");
                String falseValue = parts[2].trim().replace("'", "");
                // 简单条件判断：field=value
                if (condition.contains("="))
                {
                    String[] condParts = condition.split("=");
                    if (condParts.length == 2)
                    {
                        Object fieldValue = srcVal(sourceRow, condParts[0].trim());
                        if (fieldValue != null && String.valueOf(fieldValue).equals(condParts[1].trim().replace("'", "")))
                        {
                            return trueValue;
                        }
                        return falseValue;
                    }
                }
            }
            return value;
        }
        else if (upperFormula.startsWith("COALESCE("))
        {
            // COALESCE(field1, field2, defaultValue)
            String args = formula.substring(9, formula.length() - 1);
            String[] fields = args.split(",");
            for (String field : fields)
            {
                String fieldName = field.trim().replace("'", "");
                Object fieldValue = srcVal(sourceRow, fieldName);
                if (fieldValue != null) return fieldValue;
            }
            return null;
        }

        return value;
    }

    /**
     * 应用值映射
     */
    private Object applyMapping(Object value, Map<String, String> mappingConfig)
    {
        if (value == null || mappingConfig == null) return value;

        String strValue = String.valueOf(value);
        String mappedValue = mappingConfig.get(strValue);
        return mappedValue != null ? mappedValue : value;
    }
}
