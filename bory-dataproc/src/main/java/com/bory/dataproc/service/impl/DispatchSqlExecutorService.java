package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.config.DispatchSyncSettings;
import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.domain.dto.MappingProgressInfo;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import com.bory.dataproc.support.JdbcErrorMessages;
import com.bory.dataproc.support.OrgSyncTargets;
import com.bory.dataproc.support.TargetLookupResolver;
import com.bory.system.organization.IOrgSyncGateway;
import com.bory.system.organization.OrgSyncOutcome;
import com.bory.system.organization.OrgSyncRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL执行器Service实现
 *
 * @author bory
 */
@Service
public class DispatchSqlExecutorService implements IDispatchSqlExecutorService
{
    private static final Logger log = LoggerFactory.getLogger(DispatchSqlExecutorService.class);

    /** 主库 DataSource Bean 名（dat_source 元数据所在库） */
    private static final String MASTER_DS_BEAN = "masterDataSource";

    /** DI 运行参数(元数据缓存开关/TTL、默认批大小)，未注入时回落安全默认值 */
    @Autowired(required = false)
    private DispatchSyncSettings settings;

    /** dispatch_source.password 的 AES-256-GCM 双读解密（Q032/BORY-12-0074） */
    @Autowired
    private CredentialCipher credentialCipher;

    /** 组织域受控写入网关（hr_org 目标不走通用 JDBC 直写，必须经组织域事务与审计） */
    @Autowired(required = false)
    private IOrgSyncGateway orgSyncGateway;

    private static final DispatchSyncSettings DEFAULT_SETTINGS = new DispatchSyncSettings();

    /** 元数据缓存(数据源配置/表列/唯一索引)，键见 metaKey*；仅在 di.cache.enabled=true 时写入 */
    private final Map<String, CachedMeta> metaCache = new ConcurrentHashMap<>();

    /** 增量首跑/试跑读取上限：试跑只为出计划，不做全表搬运 */
    private static final int DRY_RUN_READ_LIMIT = 5000;

    /** 视图保存期预检的语句超时：保存是同步的页面动作，不能让一条病态视图把请求挂住 */
    private static final int PREFLIGHT_TIMEOUT_SEC = 20;

    /** 时间水位字符串的秒级基底格式(亚秒部分由 wmFraction 追加) */
    private static final String WM_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    /** 水位时间的秒级基底格式(亚秒由 wmFraction 追加，不能在这里截掉：截到秒会让下一轮把边界那一秒重搬) */
    private static final java.time.format.DateTimeFormatter WM_DT_FMT =
            java.time.format.DateTimeFormatter.ofPattern(WM_TIME_PATTERN);

    /** 历史 Druid 键 → dat_source.code 兼容别名（命名收敛前旧值兜底） */
    private static final Map<String, String> LEGACY_ALIAS = new LinkedHashMap<>();

    static
    {
        LEGACY_ALIAS.put("master", "DB2610003");
        LEGACY_ALIAS.put("slave", "DB2610003");
        LEGACY_ALIAS.put("erp", "DB2610002");
    }

    /** #{param} 占位符正则 */
    private static final Pattern PARAM_PATTERN = Pattern.compile("#\\{(\\w+)}");

    /** SQL语句首关键词提取 */
    private static final Pattern SQL_KEYWORD_PATTERN = Pattern.compile("^\\s*(\\w+)");

    /**
     * 语句类型收口：所有过 validateSql 的入口（交互式执行、视图测试、调度的源查询）都只允许读语句。
     *
     * <p>原先这里是一份含 DROP/ALTER/TRUNCATE/EXEC 的通用白名单，注释写「仅对非只读入口生效」，
     * 但全仓 executeSql 的调用方一律 setReadOnly(true)，也就是没有任何入口真的需要那份宽白名单——
     * 它只是把「调度源查询能写库」这件事留成了默认值。唯一还需要写权限的路径不在关键词判定上：
     * executeDataMapping 的目标端写入由内部拼装的 INSERT/UPDATE/ON DUPLICATE 语句完成，
     * auto_add_column=1 时的 ALTER TABLE ADD COLUMN 走 ensureColumn，两者都不经过 validateSql，
     * 所以收紧白名单不影响任何合法落库。</p>
     */
    private static final Set<String> READ_ONLY_KEYWORDS = new HashSet<>(Arrays.asList("SELECT", "WITH"));

    /**
     * 有连接实现的库类型：与 buildJdbcUrl/loadDriver 的 switch 一一对应。
     * db_type 下拉里的 API 没有连接器，选中即在建连处抛「不支持的数据库类型」，所以它不可用。
     */
    private static final Set<String> CONNECTOR_DB_TYPES = new HashSet<>(
            Arrays.asList("MYSQL", "SQLSERVER", "ORACLE", "POSTGRESQL", "DAMENG"));

    /**
     * 只读入口的禁用构造：只在骨架上匹配，所以 update_time、DELETE_FLAG 这类列名和
     * 注释里的同词不会被误判(REPLACE()/NOLOCK 是常用读写法，故意不在名单里)。
     */
    private static final Pattern READONLY_FORBIDDEN = Pattern.compile(
            "\\b(insert|update|delete|drop|alter|truncate|rename|grant|revoke|merge|call|exec|execute"
          + "|shutdown|commit|rollback|savepoint|transaction|outfile|dumpfile|load_file|load_data"
          + "|sleep|benchmark|xp_cmdshell)\\b"
          + "|\\binto\\s+(?![@?])",
            Pattern.CASE_INSENSITIVE);

    @Override
    public List<Map<String, Object>> listDataSources()
    {
        List<Map<String, Object>> result = new ArrayList<>();
        DataSource master;
        try
        {
            master = SpringUtils.getBean(MASTER_DS_BEAN);
        }
        catch (Exception e)
        {
            log.warn("主数据源不可用，数据源列表返回空", e);
            return result;
        }
        // 护栏管语句不管范围：可选数据源就是能读到的范围，所以停用的源不再出现在下拉里
        // （原先只过 del_flag，一条合法 SELECT 就能把已停登记的库读出来）
        String sql = "SELECT code, name, db_type, status FROM dispatch_source "
                   + "WHERE is_deleted = '0' AND status = '1' ORDER BY source_category, code";
        try (Connection c = master.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql))
        {
            while (rs.next())
            {
                Map<String, Object> info = new LinkedHashMap<>();
                String code = rs.getString("code");
                String dbType = rs.getString("db_type");
                info.put("name", code);
                info.put("label", rs.getString("name") + "(" + code + ")");
                info.put("dbType", dbType);
                info.put("status", rs.getString("status"));
                // available 由真实状态派生：能不能连取决于有没有对应的连接实现（API 类型没有，
                // 选中只会在建连处抛「不支持的数据库类型」）；原先硬编码 true 让下游拿不到任何不可用信号
                info.put("available", dbType != null && CONNECTOR_DB_TYPES.contains(dbType.trim().toUpperCase()));
                result.add(info);
            }
        }
        catch (SQLException e)
        {
            log.warn("查询数据源列表失败", e);
        }
        return result;
    }

    @Override
    public List<String> listDatabases(String sourceName)
    {
        List<String> databases = new ArrayList<>();
        try (Connection conn = openConnection(sourceName))
        {
            String dbType = getDbType(sourceName);
            if ("mysql".equals(dbType))
            {
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery("SHOW DATABASES"))
                {
                    while (rs.next())
                    {
                        databases.add(rs.getString(1));
                    }
                }
            }
            else if ("sqlserver".equals(dbType))
            {
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(
                             "SELECT name FROM sys.databases WHERE name NOT IN ('master','tempdb','model','msdb') ORDER BY name"))
                {
                    while (rs.next())
                    {
                        databases.add(rs.getString(1));
                    }
                }
            }
        }
        catch (SQLException e)
        {
            log.error("查询数据库列表失败: sourceName={}", sourceName, e);
            throw new ServiceException("查询数据库列表失败，请检查数据源配置或稍后重试");
        }
        return databases;
    }

    @Override
    public List<String> listTables(String sourceName, String databaseName)
    {
        List<String> tables = new ArrayList<>();
        try (Connection conn = openConnection(sourceName))
        {
            String dbType = getDbType(sourceName);
            if ("mysql".equals(dbType))
            {
                String sql = "SELECT table_name FROM information_schema.tables WHERE table_schema = ? ORDER BY table_name";
                try (PreparedStatement ps = conn.prepareStatement(sql))
                {
                    ps.setString(1, databaseName);
                    try (ResultSet rs = ps.executeQuery())
                    {
                        while (rs.next())
                        {
                            tables.add(rs.getString(1));
                        }
                    }
                }
            }
            else if ("sqlserver".equals(dbType))
            {
                // 库名为标识符不能参数化，做清洗防注入
                String safe = sanitizeIdentifier(databaseName);
                String sql = "SELECT TABLE_NAME FROM [" + safe + "].INFORMATION_SCHEMA.TABLES WHERE TABLE_TYPE = 'BASE TABLE' ORDER BY TABLE_NAME";
                try (Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery(sql))
                {
                    while (rs.next())
                    {
                        tables.add(rs.getString(1));
                    }
                }
            }
        }
        catch (SQLException e)
        {
            log.error("查询表列表失败: sourceName={}, databaseName={}", sourceName, databaseName, e);
            throw new ServiceException("查询表列表失败，请检查数据源配置或稍后重试");
        }
        return tables;
    }

    @Override
    public List<Map<String, Object>> listTableColumns(String sourceName, String databaseName, String tableName)
    {
        String ck = metaKey("cols", sourceName, databaseName, tableName);
        CachedMeta cached = metaGet(ck);
        if (cached != null)
        {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> hitRows = (List<Map<String, Object>>) cached.value;
            return hitRows;
        }
        List<Map<String, Object>> columns = new ArrayList<>();
        SourceInfo si = loadSource(sourceName);
        try (Connection conn = openConnection(si))
        {
            String dbType = dbTypeOf(si);
            String sql;
            boolean mysql = "mysql".equals(dbType);
            if (mysql)
            {
                sql = "SELECT COLUMN_NAME, DATA_TYPE, COLUMN_COMMENT, IS_NULLABLE, COLUMN_KEY, EXTRA, COLUMN_DEFAULT " +
                      "FROM information_schema.COLUMNS " +
                      "WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? " +
                      "ORDER BY ORDINAL_POSITION";
            }
            else
            {
                // SQL Server 库名为标识符，清洗后拼接；表名参数化
                String safe = sanitizeIdentifier(databaseName);
                sql = "SELECT COLUMN_NAME, DATA_TYPE, '' AS COLUMN_COMMENT, IS_NULLABLE, '' AS COLUMN_KEY, " +
                      "'' AS EXTRA, NULL AS COLUMN_DEFAULT " +
                      "FROM [" + safe + "].INFORMATION_SCHEMA.COLUMNS " +
                      "WHERE TABLE_NAME = ? " +
                      "ORDER BY ORDINAL_POSITION";
            }
            try (PreparedStatement ps = conn.prepareStatement(sql))
            {
                if (mysql)
                {
                    ps.setString(1, databaseName);
                    ps.setString(2, tableName);
                }
                else
                {
                    ps.setString(1, tableName);
                }
                try (ResultSet rs = ps.executeQuery())
                {
                    ResultSetMetaData meta = rs.getMetaData();
                    while (rs.next())
                    {
                        Map<String, Object> col = new LinkedHashMap<>();
                        for (int i = 1; i <= meta.getColumnCount(); i++)
                        {
                            col.put(meta.getColumnLabel(i).toLowerCase().replace(" ", "_"), rs.getObject(i));
                        }
                        columns.add(col);
                    }
                }
            }
        }
        catch (SQLException e)
        {
            log.error("查询列信息失败: sourceName={}, databaseName={}, tableName={}", sourceName, databaseName, tableName, e);
            throw new ServiceException("查询列信息失败，请检查目标表配置或稍后重试");
        }
        metaPut(ck, columns);
        return columns;
    }

    /**
     * 目标表上的"单列唯一索引"列名集合(含主键)。
     * UPSERT 用它判断能否安全使用 INSERT ... ON DUPLICATE KEY UPDATE：
     * 只有匹配列自身是唯一索引时，冲突判定才等价于按该列判重；否则 ODKU 会按别的唯一键
     * (如自增主键)误判，写出错误数据，此时必须退回"批量探测存在性 + 分别批量 UPDATE/INSERT"。
     */
    private Set<String> uniqueSingleColumns(SourceInfo si, String databaseName, String tableName)
    {
        String ck = metaKey("uniq", si.code, databaseName, tableName);
        CachedMeta cached = metaGet(ck);
        if (cached != null)
        {
            @SuppressWarnings("unchecked")
            Set<String> hit = (Set<String>) cached.value;
            return hit;
        }
        Set<String> cols = new HashSet<>();
        try (Connection conn = openConnection(si))
        {
            String sql;
            boolean mysql = "mysql".equals(dbTypeOf(si));
            List<String> args = new ArrayList<>();
            if (mysql)
            {
                // 单列唯一索引：按索引名分组，只保留恰好一列的组；MAX() 兼容 ONLY_FULL_GROUP_BY
                sql = "SELECT MAX(COLUMN_NAME) FROM information_schema.STATISTICS "
                    + "WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND NON_UNIQUE = 0 "
                    + "GROUP BY INDEX_NAME HAVING COUNT(*) = 1";
                args.add(databaseName == null || databaseName.isEmpty() ? conn.getCatalog() : databaseName);
                args.add(tableName);
            }
            else
            {
                // SQL Server：唯一索引(含主键)且仅单列
                String safe = sanitizeIdentifier(databaseName);
                sql = "SELECT col.name FROM [" + safe + "].sys.indexes i "
                    + "JOIN [" + safe + "].sys.index_columns ic ON ic.object_id = i.object_id AND ic.index_id = i.index_id "
                    + "JOIN [" + safe + "].sys.columns col ON col.object_id = i.object_id AND col.column_id = ic.column_id "
                    + "WHERE i.is_unique = 1 AND i.type < 25 AND OBJECT_NAME(i.object_id) = ? "
                    + "GROUP BY i.name, col.name HAVING COUNT(*) = 1";
                args.add(tableName);
            }
            try (PreparedStatement ps = conn.prepareStatement(sql))
            {
                for (int i = 0; i < args.size(); i++)
                {
                    ps.setString(i + 1, args.get(i));
                }
                try (ResultSet rs = ps.executeQuery())
                {
                    while (rs.next())
                    {
                        cols.add(String.valueOf(rs.getObject(1)).toLowerCase());
                    }
                }
            }
        }
        catch (Exception e)
        {
            log.warn("[DI] 读取目标表唯一索引失败({}.{})", databaseName, tableName, e);
        }
        metaPut(ck, cols);
        return cols;
    }

    @Override
    public SqlExecuteResult executeSql(SqlExecuteRequest request)
    {
        SqlExecuteResult result = new SqlExecuteResult();
        long startTime = System.currentTimeMillis();

        String sql = resolveSql(request.getSql(), request.getParams());
        String validateError = validateSql(sql);
        if (validateError != null)
        {
            result.setSuccess(false);
            result.setErrorMsg(validateError);
            result.setExecuteTime(System.currentTimeMillis() - startTime);
            return result;
        }

        // 只读判定不看调用方传了什么：全仓 executeSql 的调用方（执行器控制器、视图测试、调度探测、BOM 一趟同步）
        // 目前一律 setReadOnly(true)，写分支没有任何合法使用者；把它当默认值留着，
        // 就等于给「新调用方忘了设 readOnly」预留了一条写库通道。真正要落库的写路径只有 executeDataMapping。
        String readOnlyError = readOnlyViolation(sql);
        if (readOnlyError != null)
        {
            result.setSuccess(false);
            result.setErrorMsg(readOnlyError);
            result.setExecuteTime(System.currentTimeMillis() - startTime);
            return result;
        }

        String dbType = getDbType(request.getSourceName());

        try (Connection conn = openConnection(request.getSourceName()))
        {
            if (request.getDatabaseName() != null && !request.getDatabaseName().isEmpty())
            {
                conn.setCatalog(request.getDatabaseName());
            }
            // 走到这里语句必然是单条 SELECT/WITH，不再需要按首关键词分叉到 executeUpdate
            executeQuery(conn, sql, request, result, dbType);
        }
        catch (SQLException e)
        {
            log.error("SQL执行失败: sourceName={}, databaseName={}",
                    request.getSourceName(), request.getDatabaseName(), e);
            result.setSuccess(false);
            result.setErrorMsg(e.getMessage());
        }

        result.setExecuteTime(System.currentTimeMillis() - startTime);
        return result;
    }

    /**
     * 视图保存期源端预检：让源库把整条语句<b>编译</b>一遍、一行不取。
     *
     * <p>存在的理由：{@code dat_sql_view.sql_content} 以前只在调度执行时才被源库碰一次，
     * 于是「列名无效」「参数数据类型 text 无效」「括号没配平」这类错都要等到批次失败才看得见，
     * 而那时它表现为整批回滚。2026-11-04 那六条失败全部属于这一类，配置期没有任何东西拦得住。</p>
     *
     * <p>形状与真跑一致(见 {@link #applyWatermark})：派生表包一层、先剥掉最外层尾随 ORDER BY。
     * SQL Server 的派生表里裸 ORDER BY 本身就是语法错，不剥会把一条没问题的视图判成有问题。
     * CTE(WITH 开头)当不了派生表，改成「排序后取 0 行」，编译量同样覆盖整条投影。</p>
     *
     * <p>源库连不上<b>不拦保存</b>：ERP 停机期间改视图是常态，把视图编辑变成不可用比少一次校验严重得多，
     * 跳过的代价已经写进模块档；数据源不存在/编码为空/库类型没有连接器这三类照旧拦，
     * 因为它们是配置本身错了，不是外部暂时不可达。</p>
     *
     * @return null 表示通过或已跳过；否则为可直接展示给用户的失败原因
     */
    @Override
    public String preflightViewSql(String sourceName, String databaseName, String sql)
    {
        String body = sql == null ? "" : sql.trim();
        // 先过与执行期同一份语法与只读判定：探针不该替写语句开门，也不该把多语句脚本整条送进源库
        String shapeError = validateSql(body);
        if (shapeError != null)
        {
            return shapeError;
        }
        String readOnlyError = readOnlyViolation(body);
        if (readOnlyError != null)
        {
            return readOnlyError;
        }

        SourceInfo si;
        Connection conn;
        try
        {
            si = loadSource(sourceName);
            conn = openConnection(si);
        }
        catch (ServiceException e)
        {
            String msg = e.getMessage();
            if (msg != null && msg.startsWith("连接数据源失败"))
            {
                log.warn("视图保存预检跳过(数据源暂不可达)[{}]: {}", sourceName, msg, e);
                return null;
            }
            throw e;
        }
        try (Connection c = conn)
        {
            // 切库必须先于建语句对象：MySQL 源的 jdbc_url 里不带库名，
            // 驱动在建好 Statement 之后再 setCatalog 不生效，探针会替一条没问题的视图
            // 报出「No database selected」（真跑路径 executeSql 就是这个顺序）。
            // 复用 applyCatalog，让「库名写错」在保存期就说清楚，而不是等批次失败。
            try
            {
                applyCatalog(c, databaseName);
            }
            catch (ServiceException e)
            {
                return e.getMessage();
            }
            try (Statement st = c.createStatement())
            {
                st.setQueryTimeout(PREFLIGHT_TIMEOUT_SEC);
                st.execute(buildPreflightSql(body, dbTypeOf(si)));
                return null;
            }
        }
        catch (SQLException e)
        {
            // 原样转述源库的话：它的措辞就是用户要改的依据，包一层只会丢信息
            return e.getMessage();
        }
    }

    /**
     * 编译探针的取数形状：读 0 行，但表名、列名、函数入参类型都要在源库编译通过。
     * 视图里的 {@code #{参数}} 一律给 NULL——探针不执行，占位符换成 NULL 足够让语句成形。
     */
    private String buildPreflightSql(String body, String dbType)
    {
        String inner = PARAM_PATTERN.matcher(body).replaceAll("NULL");
        boolean cte = "WITH".equals(firstKeyword(scanShape(inner).skeleton));
        if ("sqlserver".equals(dbType))
        {
            if (cte)
            {
                if (!containsOrderBy(inner))
                {
                    inner = inner + " ORDER BY 1";
                }
                return inner + " OFFSET 0 ROWS FETCH NEXT 0 ROWS ONLY";
            }
            return "SELECT TOP 0 _di_p.* FROM (" + stripTrailingOrderBy(inner) + ") AS _di_p";
        }
        if ("oracle".equals(dbType))
        {
            // Oracle 派生表不带 AS，且没有 LIMIT 0 写法
            return "SELECT * FROM (" + stripTrailingOrderBy(inner) + ") _di_p WHERE 1 = 0";
        }
        if (cte)
        {
            return stripTrailingSemicolon(inner) + " LIMIT 0";
        }
        return "SELECT * FROM (" + stripTrailingOrderBy(inner) + ") AS _di_p LIMIT 0";
    }

    /**
     * 执行数据映射：源端流式读取 → 逐行转换 → 攒批提交目标端。
     *
     * <p>与旧实现的行为差异（都是性能与正确性修复）：</p>
     * <ol>
     *   <li>不再硬编码 pageSize=10000 静默截断；改用数据库游标流式读取，内存占用与总行数无关；</li>
     *   <li>增量模式只读水位之后的数据，水位由调用方(DispatchInfoService)在成功后推进；</li>
     *   <li>UPDATE/UPSERT 不再是"每行一次存在性 SELECT + 一次写"，而是按批探测存在性后
     *       分别批量 UPDATE / 批量 INSERT；目标判重列是唯一索引(且无其它唯一约束)时，
     *       MySQL 直接走 INSERT ... ON DUPLICATE KEY UPDATE 一次成型；</li>
     *   <li>缺列检查从"每行一次 DatabaseMetaData + 可能一次 ALTER"收敛为"每批一次"，
     *       且可用 auto_add_column=0 关闭自动补列(缺失直接报错，避免悄悄写坏目标表结构)。</li>
     * </ol>
     *
     * <p>提交粒度为批：某批失败仅回滚该批(已提交批保留)。幂等性依赖判重列，
     * INSERT 模式取消/失败后重跑会重复插入，前端与日志都会明示已写入行数。</p>
     */
    @Override
    public Map<String, Object> executeDataMapping(DataMappingRequest request)
    {
        List<String> errors = new ArrayList<>();
        Map<String, Object> result = new LinkedHashMap<>();

        String operationType = request.getOperationType() != null ? request.getOperationType().toUpperCase() : "INSERT";
        // 目标表名白名单校验（防拼接注入），下游写入统一使用消毒后的值
        request.setTargetTable(sanitizeTableName(request.getTargetTable()));
        final boolean managedOrg = OrgSyncTargets.isManaged(request.getTargetTable());

        SourceInfo srcInfo = loadSource(request.getSourceName());
        SourceInfo dstInfo = loadSource(request.getTargetSourceName());
        String srcType = dbTypeOf(srcInfo);

        int batchSize = normalizeBatchSize(request.getBatchSize());
        // 试跑只为出计划，读满上限即止；真实执行默认不限行数(0=流式读到底)
        int cap;
        if (request.isDryRun())
        {
            cap = request.getMaxRowsPerRun() == null || request.getMaxRowsPerRun() <= 0
                    ? DRY_RUN_READ_LIMIT : request.getMaxRowsPerRun();
        }
        else
        {
            cap = request.getMaxRowsPerRun() == null || request.getMaxRowsPerRun() < 0 ? 0 : request.getMaxRowsPerRun();
        }

        // 1. 源查询：先解析 #{param}，再叠加增量水位谓词(水位值一律用绑定参数，列名走白名单校验)
        List<Object> srcArgs = new ArrayList<>();
        String baseSql = stripTrailingSemicolon(resolveSql(request.getSourceSql(), request.getSourceParams()));
        String validateError = validateSql(baseSql);
        if (validateError != null)
        {
            throw new ServiceException("源查询SQL不合法: " + validateError);
        }
        // 源端只许读：调度是带着库里存的账号定时无人值守跑的，
        // 首关键词白名单里有 DROP/TRUNCATE/ALTER，不补这一刀就等于给调度留了个写通道
        String srcReadonlyError = readOnlyViolation(baseSql);
        if (srcReadonlyError != null)
        {
            throw new ServiceException("源查询SQL不合法: " + srcReadonlyError);
        }
        String sourceSql = applyWatermark(baseSql, request, srcType, srcArgs, cap);

        log.info("[数据映射] 开始 - 源:{}/{}, 目标:{}/{}/{}, 操作:{}, 模式:{}, 批:{}, 上限:{}",
                request.getSourceName(), request.getSourceDatabase(),
                request.getTargetSourceName(), request.getTargetDatabase(),
                request.getTargetTable(), operationType,
                "INCR".equalsIgnoreCase(request.getSyncMode()) ? "增量" : "全量", batchSize, cap);

        // 2. 试跑：读出有界样本后交给计划生成器(只读校验，不写任何数据)
        if (request.isDryRun())
        {
            List<Map<String, Object>> sample = new ArrayList<>();
            int read = readRows(srcInfo, request, sourceSql, srcArgs, sample, cap);
            Map<String, String> fieldMapping = request.getFieldMapping();
            List<Map<String, Object>> rows = sample;
            int skipped = 0;
            if (request.getRowTransformer() != null)
            {
                List<Map<String, Object>> transformed = new ArrayList<>();
                for (Map<String, Object> r : sample)
                {
                    Map<String, Object> tr = request.getRowTransformer().apply(r);
                    if (tr == null)
                    {
                        // 试跑也要把丢弃行显式化：原因由转换器登记在请求上，随计划一起回显
                        skipped++;
                        request.takePendingDrop();
                        continue;
                    }
                    transformed.add(tr);
                }
                rows = transformed;
                fieldMapping = null;
            }
            if (rows.isEmpty())
            {
                result.put("message", skipped > 0 ? "取数 " + sample.size() + " 行，全部因反查未命中被跳过" : "源查询无数据");
                result.put("successCount", 0);
                result.put("failCount", 0);
                result.put("skippedCount", skipped);
                result.put("errors", errors);
                result.put("rowCount", 0);
                result.put("rowErrors", request.getRowErrors());
                return result;
            }
            Map<String, Object> plan = buildDryRunPlan(request, rows, fieldMapping, operationType, errors, dstInfo);
            plan.put("sourceSql", sourceSql);
            plan.put("skippedCount", skipped);
            if (skipped > 0)
            {
                plan.put("rowErrors", request.getRowErrors());
            }
            if (read >= cap)
            {
                plan.put("readCapped", cap);
                plan.put("errors", errors);
                List<String> more = new ArrayList<>();
                boolean runCapped = request.getMaxRowsPerRun() != null && request.getMaxRowsPerRun() > 0;
                String capNote;
                if (!runCapped)
                {
                    capNote = "真实执行不受此限";
                }
                else if ("INCR".equals(request.getSyncMode()))
                {
                    capNote = "真实执行同样受上限 " + cap + " 行约束，剩下的下次从同步位置接着搬";
                }
                else
                {
                    capNote = "真实执行同样只搬前 " + cap + " 行，且这趟全量不记同步位置，重跑还是这批";
                }
                more.add("源数据超过 " + cap + " 行，试跑按前 " + cap + " 行估算(" + capNote + ")");
                Object old = plan.get("errors");
                if (old instanceof List) more.addAll(((List<?>) old).stream().map(String::valueOf).collect(java.util.stream.Collectors.toList()));
                plan.put("errors", more);
                plan.put("message", plan.get("message") + "；注意：仅统计前 " + cap + " 行");
            }
            return plan;
        }

        // 3. 真实执行：流式读 + 攒批写
        int rowsRead = 0;
        int successCount = 0;
        int failCount = 0;
        int skippedCount = 0;
        int batchCount = 0;
        boolean canceled = false;
        boolean truncated = false;
        boolean aborted = false;
        // 上限截断后退不回起点之前(同值行超上限，或文本列无法退格)：水位推不动，不能当成功
        boolean wmStuck = false;
        String wmMax = null;
        // 上限探测：为确认是否真的截断、边界同值组是否被劈开，真实执行多取一行
        String probeWm = null;
        String lastWm = null;
        // 被跳过行里最小的水位值：后面的正常行会把 wmMax 推得更高，只记 skipped 挡不住"越过"，
        // 收尾时要把水位夹到它之前，补齐主数据后这些行才补得回来
        String skippedWm = null;
        // 只要配了水位列就跟踪最大值：全量首跑/全量重跑同样把水位回填给调用方，
        // 这样"先全量再切增量"不需要重新搬一遍历史数据
        final boolean trackWm = StringUtils.isNotEmpty(request.getWmColumn());
        final String wmCol = trackWm ? request.getWmColumn() : null;
        // AUTO 声明拿不到样本时 resolveWmType 只能落到 TEXT，数值水位会按字典序比大小；
        // 留一个"未定死"的标记，循环里用第一条真实水位值把类型定下来
        final String declaredWmType = request.getWmDataType();
        boolean wmTypeFixed = !isAutoWmType(declaredWmType);
        String wmType = trackWm ? resolveWmType(declaredWmType, null) : null;

        WriteCtx ctx;
        Long gatewayOperatorId = null;
        if (managedOrg)
        {
            ctx = prepareGatewayWriteCtx(request, operationType);
            gatewayOperatorId = resolveRequestOperatorId(request);
            if (gatewayOperatorId == null)
            {
                throw new ServiceException("操作人不能为空（组织同步需要记录操作人）");
            }
        }
        else
        {
            ctx = prepareWriteCtx(request, dstInfo, operationType);
        }

        try (Connection srcConn = openConnection(srcInfo); Connection dstConn = managedOrg ? null : openConnection(dstInfo))
        {
            applyCatalog(srcConn, request.getSourceDatabase());
            if (dstConn != null)
            {
                applyCatalog(dstConn, request.getTargetDatabase());
                dstConn.setAutoCommit(false);
            }

            List<Map<String, Object>> chunk = new ArrayList<>(batchSize);
            try (PreparedStatement ps = srcConn.prepareStatement(sourceSql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY))
            {
                // MySQL 用 Integer.MIN_VALUE 触发真流式游标；其它驱动按批预取
                ps.setFetchSize("mysql".equals(srcType) ? Integer.MIN_VALUE : Math.min(batchSize, 5000));
                bindArgs(ps, srcArgs);
                try (ResultSet rs = ps.executeQuery())
                {
                    ResultSetMetaData meta = rs.getMetaData();
                    int cc = meta.getColumnCount();
                    String[] colNames = new String[cc];
                    for (int i = 0; i < cc; i++) colNames[i] = meta.getColumnLabel(i + 1);

                    while (rs.next())
                    {
                        Map<String, Object> row = new LinkedHashMap<>(cc * 2);
                        for (int i = 0; i < cc; i++) row.put(colNames[i], rs.getObject(i + 1));
                        if (cap > 0 && rowsRead >= cap)
                        {
                            // 多取的一行不写入：有它就说明确实被截断，再拿它和最后一条比，判断同值组是否被劈开
                            truncated = true;
                            probeWm = trackWm ? wmToString(valueByCol(row, wmCol)) : null;
                            break;
                        }
                        rowsRead++;
                        String rowWm = trackWm ? wmToString(valueByCol(row, wmCol)) : null;
                        lastWm = rowWm;
                        Map<String, Object> mapped = transformForWrite(request, row);
                        if (mapped == null)
                        {
                            // 转换器显式丢弃该行：计 skipped 而不计 fail(未命中是主数据缺失，不是写坏)。
                            // 后面的正常行可能把水位推得更高，所以这里单独记下最小跳过值，
                            // 收尾时把水位夹到它之前，下次重跑才会先补这些行。
                            skippedCount++;
                            if (trackWm)
                            {
                                String sv = rowWm;
                                if (!wmTypeFixed && StringUtils.isNotEmpty(sv))
                                {
                                    wmType = resolveWmType(declaredWmType, sv);
                                    wmTypeFixed = true;
                                }
                                if (StringUtils.isNotEmpty(sv))
                                {
                                    skippedWm = minWm(skippedWm, sv, wmType);
                                }
                            }
                            DataMappingRequest.RowError drop = request.takePendingDrop();
                            if (drop != null)
                            {
                                addError(errors, "跳过行[" + drop.errorType + "] " + drop.rowKey + ": " + drop.errorMsg);
                            }
                            continue;
                        }
                        if (trackWm)
                        {
                            String curWm = rowWm;
                            if (!wmTypeFixed && StringUtils.isNotEmpty(curWm))
                            {
                                wmType = resolveWmType(declaredWmType, curWm);
                                wmTypeFixed = true;
                            }
                            wmMax = maxWm(wmMax, curWm, wmType);
                        }
                        if (ctx.keyed)
                        {
                            List<Object> keyVals = resolveMatchKeys(row, mapped, ctx.effKeys, request.getSourceOutKey());
                            if (keyVals == null)
                            {
                                failCount++;
                                addError(errors, "无法取得匹配键值(sourceOutKey=" + request.getSourceOutKey()
                                        + ", updateKey=" + ctx.effKey + ")");
                                continue;
                            }
                            for (int i = 0; i < ctx.effKeys.size(); i++)
                            {
                                if (!hasCol(mapped, ctx.effKeys.get(i)))
                                {
                                    mapped.put(ctx.effKeys.get(i), keyVals.get(i));
                                }
                            }
                        }
                        if (mapped.isEmpty())
                        {
                            successCount++;
                            continue;
                        }
                        chunk.add(mapped);
                        if (chunk.size() >= batchSize)
                        {
                            if (isCancelRequested(request))
                            {
                                if (dstConn != null) dstConn.rollback();
                                canceled = true;
                                chunk.clear();
                                break;
                            }
                            int[] w;
                            if (managedOrg)
                            {
                                w = writeGatewayChunk(orgSyncGateway, gatewayOperatorId, chunk, errors);
                                skippedCount += w[2];
                            }
                            else
                            {
                                w = writeAndCommit(dstConn, ctx, chunk, errors, batchCount, successCount);
                            }
                            successCount += w[0];
                            failCount += w[1];
                            batchCount++;
                            chunk.clear();
                            notifyProgress(request, "WRITING", rowsRead, successCount, failCount, batchCount, wmMax, 0L);
                            // 连续两批零成功全失败：几乎都是目标表结构/映射配错，逐行磨完几万行只是浪费时间
                            if (successCount == 0 && failCount > 0 && batchCount >= 2)
                            {
                                aborted = true;
                                addError(errors, "连续 " + batchCount + " 批全部失败，已提前中止（错误同为首条，请修正字段映射或目标表结构后重跑）");
                                break;
                            }
                        }
                        if (cap > 0 && rowsRead >= cap)
                        {
                            truncated = true;
                            break;
                        }
                    }
                    if (!canceled && !aborted && !chunk.isEmpty())
                    {
                        int[] w;
                        if (managedOrg)
                        {
                            w = writeGatewayChunk(orgSyncGateway, gatewayOperatorId, chunk, errors);
                            skippedCount += w[2];
                        }
                        else
                        {
                            w = writeAndCommit(dstConn, ctx, chunk, errors, batchCount, successCount);
                        }
                        successCount += w[0];
                        failCount += w[1];
                        batchCount++;
                        chunk.clear();
                    }
                }
            }

            // 跳过行/上限截断都会让"被接收行的最大值"跨过没读到的行：把水位夹到它们之前。
            // 宁可下次多读（UPDATE/UPSERT 幂等；INSERT 会重复边界行）也不能永久漏行。
            String wmClampNote = null;
            if (trackWm && StringUtils.isNotEmpty(wmMax))
            {
                // 两个夹取目标取更保守的一个；上限卡死的判定必须用"接收行最大值"，不能被跳过行夹取的结果污染
                String clampTo = null;
                // 探测行与最后一条同值 ⇒ 边界同值组被劈开；文本列受库排序规则影响，
                // Java 字符串比较无法证明"不同"，一律按可能同值处理
                boolean boundarySplit = truncated && ("TEXT".equals(wmType)
                        || (StringUtils.isNotEmpty(probeWm) && StringUtils.isNotEmpty(lastWm)
                            && cmpWm(probeWm, lastWm, wmType) == 0));
                if (boundarySplit)
                {
                    String beforeCap = wmBefore(wmMax, wmType);
                    if (beforeCap == null)
                    {
                        // 文本列没有"退一格"语义：推进到边界会永久漏掉被截断的同值行
                        wmStuck = true;
                        wmClampNote = "；已达单次上限且同步位置值无法退到边界之前(文本类型或该值无法解析)，本次不推进水位，下轮仍是同一批；请调大单次上限或改用唯一的递增列";
                        addError(errors, "同步位置值无法退到其之前(文本类型或该值无法解析)：与水位同值的行可能被截断漏读");
                    }
                    else if (StringUtils.isNotEmpty(request.getWmFrom())
                            && cmpWm(beforeCap, request.getWmFrom(), wmType) <= 0)
                    {
                        // 退一格后回到本次起点：边界值的行数超过单次上限，下一轮还是同一批。
                        // 按"下次从同步位置继续"报成功会让调度一直空转（INSERT 还会每轮累积重复行）
                        String boundary = wmMax;
                        wmStuck = true;
                        wmClampNote = "；已达单次上限且卡在同一同步位置值(" + boundary + ")的行中，本次不推进水位，下轮仍是同一批；请调大单次上限或改用唯一的递增列";
                        addError(errors, "同一同步位置值(" + boundary + ")的行数超过单次上限 " + cap + "，水位无法推进");
                    }
                    else
                    {
                        clampTo = beforeCap;
                        wmClampNote = "；已达单次上限，同步位置退到边界值之前，下次会把边界同一值的行整组重读";
                    }
                }
                if (StringUtils.isNotEmpty(skippedWm))
                {
                    String beforeSkip = wmBefore(skippedWm, wmType);
                    if (beforeSkip == null)
                    {
                        // 文本水位没有"减一"语义：保持本次起点，整段下次重读
                        clampTo = null;
                        wmMax = StringUtils.isNotEmpty(request.getWmFrom()) ? request.getWmFrom() : null;
                        wmClampNote = (wmClampNote == null ? "" : wmClampNote)
                                + "；有跳过行且同步位置值无法按时间/数值退格(类型不支持或该值无法解析)，同步位置保持不变，下次会重读本段";
                    }
                    else if (!maxWm(wmMax, beforeSkip, wmType).equals(beforeSkip))
                    {
                        clampTo = minWm(clampTo, beforeSkip, wmType);
                        wmClampNote = (wmClampNote == null ? "" : wmClampNote)
                                + "；有跳过行，同步位置夹在最早跳过值 " + skippedWm + " 之前，补齐主数据后重跑会补搬这些行";
                    }
                }
                if (wmStuck)
                {
                    wmMax = null;
                }
                else if (clampTo != null)
                {
                    wmMax = clampTo;
                }
            }

            String msg = String.format((aborted ? "已中止: " : "完成: ") + "读取%d行, 成功%d条, 失败%d条, 提交%d批",
                    rowsRead, successCount, failCount, batchCount)
                    // 只在真有丢弃时追加，历史「读取/成功/失败/批」四段文案保持一字不差
                    + (skippedCount > 0 ? ", 跳过" + skippedCount + "条" : "");
            if (aborted)
            {
                msg += StringUtils.isNotEmpty(request.getWmColumn())
                        ? "（同步位置未更新，修好映射后重跑会从本次起点继续）"
                        : "（本次整表取数不记同步位置，修好映射后重跑会从表头重搬）";
            }
            if (truncated)
            {
                // 「下次从同步位置继续」只有登记了水位列才成立；封顶的全量取数不登记水位（见 applySyncStrategy），
                // 截的是按第一列排序的前 N 行，重跑还是同一批——沿用那句等于给用户一个假承诺。
                msg += StringUtils.isNotEmpty(request.getWmColumn())
                        ? (wmStuck
                                ? "（已达单次上限 " + cap + " 行，且卡在同一同步位置值的行中，本次水位不推进）"
                                : "（已达单次上限 " + cap + " 行，下次从同步位置继续）")
                        : "（已达单次上限 " + cap + " 行，本次整表取数未读完）";
            }
            if (canceled)
            {
                msg = "已取消: 读取" + rowsRead + "行, 成功" + successCount + "条, 提交" + batchCount + "批（已提交部分不回滚）";
            }
            int details = request.getRowErrors().size();
            if (skippedCount > 0)
            {
                addError(errors, "跳过" + skippedCount + "行(" + (managedOrg ? "目标组织不存在或已删除" : "反查未命中或转换判空") + ")"
                        + (details < skippedCount ? "，行级明细只留前" + details + "条" : "")
                        + "；同步位置最多推进到最早跳过行之前");
            }
            if (!errors.isEmpty())
            {
                msg += " | 首条错误: " + errors.get(0);
            }
            if (StringUtils.isNotEmpty(wmClampNote))
            {
                msg += wmClampNote;
            }
            result.put("message", msg);
            result.put("rowsRead", rowsRead);
            result.put("successCount", successCount);
            result.put("writtenCount", successCount);
            result.put("failCount", failCount);
            result.put("skippedCount", skippedCount);
            result.put("batchCount", batchCount);
            result.put("canceled", canceled);
            result.put("truncated", truncated);
            result.put("wmStuck", wmStuck);
            result.put("wmTo", wmMax);
            result.put("errors", errors);
            log.info("[数据映射] {}", msg);
            return result;
        }
        catch (SQLException e)
        {
            // 能走到这里的只有源端：连接中断/SQL 语法/列名或类型不对
            log.error("[数据映射] 源查询执行失败: sourceName={}, sourceDatabase={}, wmColumn={}",
                    request.getSourceName(), request.getSourceDatabase(), request.getWmColumn(), e);
            throw new ServiceException(sourceQueryMessage(e, request));
        }
    }

    /**
     * 源端异常转述：数据库原始报错只进日志，回显给用户的是不含表名/列名/DB 明细的通用提示；
     * 只在错误文本确实点到水位列时提醒核对增量标记列配置（不把列名或原话回显前端）。
     *
     * <p>过去无论源查询报什么(列不存在、text 列不能 RTRIM、语法不支持)都固定追加
     * "请核对增量标记列是否存在于源查询结果"，把人往错的方向带。</p>
     */
    private String sourceQueryMessage(SQLException e, DataMappingRequest req)
    {
        String raw = e.getMessage() == null ? "" : e.getMessage().trim();
        String wm = req.getWmColumn();
        if (StringUtils.isNotEmpty(wm) && raw.toLowerCase().contains(wm.toLowerCase()))
        {
            return "源查询执行失败：请核对增量标记列在源查询结果中的名称与类型";
        }
        return "源查询执行失败，请检查源查询语句或联系管理员";
    }

    /**
     * 写入并提交一批。
     *
     * <p>失败只回滚当前批，已提交批保留；抛出的是运行时异常，因此不会被源查询的
     * SQLException 分支吞掉——过去把"目标表写入失败"和"源端 SQL 报错"混成同一句话，
     * 排错方向直接被带偏。</p>
     */
    private int[] writeAndCommit(Connection dstConn, WriteCtx ctx, List<Map<String, Object>> chunk,
                                 List<String> errors, int committedBatches, int committedRows) throws SQLException
    {
        try
        {
            int[] w = writeMappedChunk(dstConn, ctx, chunk, errors);
            dstConn.commit();
            return w;
        }
        catch (SQLException batchErr)
        {
            try { dstConn.rollback(); } catch (SQLException ignore)
            {
                // 清理路径：保留原始异常
                log.warn("[数据映射] 目标库回滚失败，保留原始写入异常: targetTable={}", ctx.table, ignore);
            }
            log.error("[数据映射] 写入提交失败: targetTable={}, committedBatches={}, committedRows={}",
                    ctx.table, committedBatches, committedRows, batchErr);
            throw new ServiceException("数据映射写入失败(已提交 "
                    + committedBatches + " 批 / " + committedRows + " 行)，请检查目标表配置或稍后重试");
        }
    }

    /** 批大小归一：非法/缺省回落全局默认(di.sync.batch_size)，并夹在 50~50000 */
    private int normalizeBatchSize(Integer batchSize)
    {
        int def = cfg().defaultBatchSize();
        if (batchSize == null || batchSize <= 0) return def;
        return Math.min(50000, Math.max(50, batchSize));
    }

    private boolean isCancelRequested(DataMappingRequest request)
    {
        Supplier<Boolean> s = request.getCancelSignal();
        if (s == null) return false;
        try { return Boolean.TRUE.equals(s.get()); } catch (Exception e)
        {
            log.warn("[数据映射] 查询取消信号失败，按未取消处理", e);
            return false;
        }
    }

    private void notifyProgress(DataMappingRequest request, String phase, int rowsRead, int written,
                                int fail, int batchCount, String wm, long totalRows)
    {
        Consumer<MappingProgressInfo> listener = request.getProgressListener();
        if (listener == null) return;
        try
        {
            listener.accept(new MappingProgressInfo(phase, rowsRead, written, fail, batchCount, wm, totalRows));
        }
        catch (Exception e)
        {
            log.warn("[DI] 进度回调异常: phase={}, rowsRead={}, written={}", phase, rowsRead, written, e);
        }
    }

    /** 试跑/流式共用的有界读取：把源行原样收进 sink，返回读取行数 */
    private int readRows(SourceInfo si, DataMappingRequest request, String sql, List<Object> args,
                         List<Map<String, Object>> sink, int limit)
    {
        try (Connection conn = openConnection(si))
        {
            // 必须先切库再 prepare：MySQL 服务端预编译会在 parse 阶段解析表名，
            // 与连接声明一起写会赶在 setCatalog 之前，报"No database selected"
            applyCatalog(conn, request.getSourceDatabase());
            try (PreparedStatement ps = conn.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY))
            {
            ps.setFetchSize("mysql".equals(dbTypeOf(si)) ? Integer.MIN_VALUE : 2000);
            bindArgs(ps, args);
            try (ResultSet rs = ps.executeQuery())
            {
                ResultSetMetaData meta = rs.getMetaData();
                int cc = meta.getColumnCount();
                String[] names = new String[cc];
                for (int i = 0; i < cc; i++) names[i] = meta.getColumnLabel(i + 1);
                int n = 0;
                while (rs.next())
                {
                    Map<String, Object> row = new LinkedHashMap<>(cc * 2);
                    for (int i = 0; i < cc; i++) row.put(names[i], rs.getObject(i + 1));
                    sink.add(row);
                    if (++n >= limit) break;
                }
                return n;
            }
            }
        }
        catch (SQLException e)
        {
            log.error("源数据查询失败: sourceName={}", si.code, e);
            throw new ServiceException("源数据查询失败，请检查源查询语句或联系管理员");
        }
    }

    private void bindArgs(PreparedStatement ps, List<Object> args) throws SQLException
    {
        if (args == null) return;
        for (int i = 0; i < args.size(); i++)
        {
            ps.setObject(i + 1, args.get(i));
        }
    }

    private void applyCatalog(Connection conn, String databaseName)
    {
        if (conn == null || databaseName == null || databaseName.isEmpty()) return;
        try { conn.setCatalog(databaseName); }
        catch (SQLException e)
        {
            log.error("切换数据库失败: databaseName={}", databaseName, e);
            throw new ServiceException("切换数据库失败，请检查数据库配置或联系管理员");
        }
    }

    /**
     * 叠加取数条件与增量水位谓词。
     *
     * <p>用派生表包装原查询(而非在原 SQL 上做字符串截取)：原查询可能是数据开发保存的复杂 SQL，
     * 任何 WHERE/ORDER BY 定位式改写都不安全。包装前先去掉了内层尾随 ORDER BY
     * （SQL Server 不允许子查询无 TOP/OFFSET 地带 ORDER BY，且排序由外层决定）。</p>
     *
     * <p>水位列名先做标识符白名单校验再按方言加引号；水位值一律走绑定参数，不参与字符串拼接。</p>
     */
    private String applyWatermark(String baseSql, DataMappingRequest req, String dbType, List<Object> args, int cap)
    {
        String out = baseSql;
        String asKeyword = ("oracle".equals(dbType) || "dameng".equals(dbType)) ? " " : " AS ";
        // 取数条件写在"源查询结果"的列上，用派生表包一层：原查询可能是数据开发保存的复杂 SQL，
        // 任何定位式改写都不安全；包一层同时保证整表源与 SQL 视图源语义一致
        if (StringUtils.isNotEmpty(req.getFilterExpr()))
        {
            out = "SELECT * FROM (" + stripTrailingOrderBy(out) + ")" + asKeyword + "_di_f WHERE ("
                    + validateFilterExpr(req.getFilterExpr()) + ")";
        }
        boolean incr = "INCR".equalsIgnoreCase(req.getSyncMode());
        boolean wrapped = false;
        if (incr && StringUtils.isNotEmpty(req.getWmColumn()) && StringUtils.isNotEmpty(req.getWmFrom()))
        {
            String col = validateColumnName(req.getWmColumn());
            String alias = "_di_w";
            String inner = stripTrailingOrderBy(out);
            String type = resolveWmType(req.getWmDataType(), req.getWmFrom());
            // 安全余量只对时间列有意义：递增编号按 >= 回看会把"上一个编号"那一行再处理一遍
            boolean gte = "TIME".equals(type) && req.getWmSafeLagSec() != null && req.getWmSafeLagSec() > 0;
            Object bound = wmBoundValue(req.getWmFrom(), type, gte ? req.getWmSafeLagSec() : 0);
            if (bound == null)
            {
                throw new ServiceException("同步位置的值无法按 " + type + " 解析: " + req.getWmFrom());
            }
            out = "SELECT * FROM (" + inner + ")" + asKeyword + alias + " WHERE " + alias + "." + quoteIdent(col, dbType)
                    + (gte ? " >= ?" : " > ?");
            args.add(bound);
            wrapped = true;
        }
        // 真实执行多取一行做截断探测：确认后面还有数据、边界同值组是否被劈开；试跑不需要探测行
        int fetch = (cap > 0 && !req.isDryRun() && cap < Integer.MAX_VALUE) ? cap + 1 : cap;
        if (cap > 0)
        {
            // 限流/试跑要有确定边界：按水位列排序，保证"截断"截掉的是水位之后的尾部而不是随机行
            if (incr && StringUtils.isNotEmpty(req.getWmColumn()))
            {
                String wq = quoteIdent(validateColumnName(req.getWmColumn()), dbType);
                out = out + " ORDER BY " + (wrapped ? "_di_w." + wq : wq);
            }
            if ("sqlserver".equals(dbType))
            {
                if (!containsOrderBy(out)) out = out + " ORDER BY 1";
                out = out + " OFFSET 0 ROWS FETCH NEXT " + fetch + " ROWS ONLY";
            }
            else
            {
                out = out + " LIMIT " + fetch;
            }
        }
        return out;
    }

    /** 列名白名单：仅允许常规标识符，杜绝把列名当注入入口 */
    private String validateColumnName(String name)
    {
        String v = name == null ? "" : name.trim();
        if (!v.matches("[A-Za-z_][A-Za-z0-9_]{0,63}"))
        {
            throw new ServiceException("非法的列名: " + name);
        }
        return v;
    }

    /** 取数条件里禁止出现的关键字：只允许过滤表达式，不允许任何 DDL/DML/子查询拼盘/文件与探针函数 */
    private static final Pattern FILTER_FORBIDDEN = Pattern.compile(
            "\\b(insert|update|delete|drop|alter|create|truncate|rename|grant|revoke|merge|replace|call|exec|"
          + "execute|outfile|dumpfile|load_file|load_data|sleep|benchmark|pg_sleep|xp_cmdshell|sp_|shutdown|"
          + "commit|rollback|transaction|grant)\\b|union\\s+select|information_schema|\\bmysql\\.|\\bsys\\.",
            Pattern.CASE_INSENSITIVE);

    /**
     * 取数条件校验：去注释、拒多语句与危险关键字、括号配平，并允许用户顺手写开头的 WHERE。
     *
     * <p>条件本身是作者手写的 SQL 片段(与「数据开发」里保存的视图 SQL 同一信任级别)，
     * 但它会被拼进本轮实际执行的语句，所以只放行"一个布尔表达式"这一种形状。</p>
     */
    @Override
    public String validateFilterExpr(String raw)
    {
        if (raw == null) return null;
        String v = raw.trim();
        if (v.isEmpty()) return null;
        if (v.length() > 1000)
        {
            throw new ServiceException("取数条件过长(" + v.length() + " 字符)，请精简或改用数据开发 SQL 视图");
        }
        // 分号/注释/危险关键字一律在"抹掉字符串字面量后的骨架"上判断：
        // 否则 part = '#333' 这种合法取值会被当成注释，'DROP' 这类字面量会被误判
        String masked = maskQuotedLiterals(v);
        if (masked.contains(";")) throw new ServiceException("取数条件不允许包含分号(只写一个过滤表达式)");
        if (masked.contains("--") || masked.contains("/*") || masked.contains("*/") || masked.contains("#"))
        {
            throw new ServiceException("取数条件不允许包含 SQL 注释");
        }
        if (v.regionMatches(true, 0, "WHERE", 0, 5) && (v.length() == 5 || !Character.isLetterOrDigit(v.charAt(5))))
        {
            v = v.substring(5).trim();
        }
        Matcher m = FILTER_FORBIDDEN.matcher(masked);
        if (m.find())
        {
            throw new ServiceException("取数条件含禁用的关键字或对象: " + m.group() + "（只允许字段/常量/比较与逻辑运算）");
        }
        if (v.toUpperCase().matches(".*(AND|OR|>|<|=|,|\\()\\s*$"))
        {
            throw new ServiceException("取数条件末尾不完整，请检查最后一个条件是否写全");
        }
        int depth = 0;
        boolean inStr = false;
        char quote = 0;
        for (int i = 0; i < v.length(); i++)
        {
            char c = v.charAt(i);
            if (inStr)
            {
                if (c == quote) inStr = false;
                continue;
            }
            if (c == '\'' || c == '"') { inStr = true; quote = c; continue; }
            if (c == '(') depth++;
            else if (c == ')') { depth--; if (depth < 0) throw new ServiceException("取数条件括号不匹配"); }
        }
        if (depth != 0) throw new ServiceException("取数条件括号不匹配");
        return v;
    }

    /**
     * LOOKUP 反查取数：SQL 由 TargetLookupResolver 从白名单形状拼出，值全部走绑定参数，
     * 因此这里不再做关键字改写，只加两道闸——只读护栏(与视图测试同一份实现)与行数上限。
     */
    @Override
    public List<Map<String, Object>> lookupRows(String sourceName, String databaseName, String sql,
                                                List<Object> params, int maxRows)
    {
        String readOnlyError = readOnlyViolation(sql);
        if (readOnlyError != null)
        {
            throw new ServiceException("LOOKUP 反查被只读护栏拒绝: " + readOnlyError);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = openConnection(sourceName))
        {
            applyCatalog(conn, databaseName);
            try (PreparedStatement ps = conn.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY))
            {
                if (maxRows > 0)
                {
                    ps.setMaxRows(maxRows);
                }
                bindArgs(ps, params);
                try (ResultSet rs = ps.executeQuery())
                {
                    ResultSetMetaData meta = rs.getMetaData();
                    int cc = meta.getColumnCount();
                    String[] names = new String[cc];
                    for (int i = 0; i < cc; i++) names[i] = meta.getColumnLabel(i + 1);
                    while (rs.next())
                    {
                        Map<String, Object> row = new LinkedHashMap<>(cc * 2);
                        for (int i = 0; i < cc; i++) row.put(names[i], rs.getObject(i + 1));
                        rows.add(row);
                    }
                }
            }
        }
        catch (SQLException e)
        {
            log.error("LOOKUP 反查失败: sourceName={}, databaseName={}", sourceName, databaseName, e);
            throw new ServiceException("LOOKUP 反查失败，请检查反查配置或联系管理员");
        }
        return rows;
    }

    /**
     * LOOKUP 保存期校验：形状(parse 白名单)＋只读护栏两道，返回 null 才算合法。
     * 只读护栏跑的是预载那条 SQL(带全部条件列)，比逐键那条更宽，能顺带查出列名写错形状的情况。
     */
    @Override
    public String validateLookupSql(String expression)
    {
        TargetLookupResolver.Spec spec;
        try
        {
            spec = TargetLookupResolver.parse(expression);
        }
        catch (ServiceException e)
        {
            return e.getMessage();
        }
        return readOnlyViolation(spec.preloadSql());
    }

    /** 把单/双引号里的字面量替换成占位空串，得到只剩结构的关键字扫描骨架 */
    private String maskQuotedLiterals(String v)
    {
        StringBuilder sb = new StringBuilder(v.length());
        char quote = 0;
        for (int i = 0; i < v.length(); i++)
        {
            char c = v.charAt(i);
            if (quote != 0)
            {
                if (c == quote) { quote = 0; sb.append("''"); }
                continue;
            }
            if (c == '\'' || c == '"') { quote = c; sb.append(c); continue; }
            sb.append(c);
        }
        return sb.toString();
    }

    private String quoteIdent(String name, String dbType)
    {
        if ("mysql".equals(dbType)) return "`" + name + "`";
        if ("sqlserver".equals(dbType)) return "[" + name + "]";
        return "\"" + name + "\"";
    }

    /** 去掉尾随 ORDER BY(仅当它确实属于最外层，括号深度检查复用 containsOrderBy) */
    private String stripTrailingOrderBy(String sql)
    {
        String s = stripTrailingSemicolon(sql);
        String upper = s.toUpperCase();
        int idx = upper.lastIndexOf("ORDER BY");
        if (idx < 0) return s;
        // 落在括号内的 ORDER BY(如窗口函数)不能截
        int depth = 0;
        for (int i = 0; i < idx; i++)
        {
            char c = s.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
        }
        if (depth != 0) return s;
        if (!containsOrderBy(s.substring(idx))) return s;
        return s.substring(0, idx).trim();
    }

    /** 声明为空或 AUTO：类型要等第一个真实水位值才能定下来 */
    private boolean isAutoWmType(String declared)
    {
        return StringUtils.isEmpty(declared) || "AUTO".equalsIgnoreCase(declared.trim());
    }

    /** 水位类型归一：AUTO 按字面值自动判定(时间 > 数值 > 文本) */
    private String resolveWmType(String declared, String sample)
    {
        String d = declared == null ? "AUTO" : declared.trim().toUpperCase();
        if ("TIME".equals(d) || "NUMBER".equals(d) || "TEXT".equals(d)) return d;
        String s = sample == null ? "" : sample.trim();
        if (s.matches("\\d{4}-\\d{2}-\\d{2}([ T]\\d{2}:\\d{2}(:\\d{2})?(\\.\\d+)?)?")) return "TIME";
        if (s.matches("[-+]?\\d+(\\.\\d+)?")) return "NUMBER";
        return "TEXT";
    }

    /** 水位字符串 → 绑定参数(时间可回看秒数，亚秒精度原样保留) */
    private Object wmBoundValue(String from, String type, Integer safeLagSec)
    {
        String v = from.trim();
        if ("NUMBER".equals(type))
        {
            try { return new BigDecimal(v); } catch (NumberFormatException e) { return null; }
        }
        if ("TIME".equals(type))
        {
            Timestamp ts = parseWmTimestamp(v);
            if (ts == null) return null;
            int lag = safeLagSec == null ? 0 : safeLagSec;
            if (lag <= 0) return ts;
            // 回看只按整秒平移，毫秒/微秒部分保持原值，否则边界时间会被多抹掉一截
            Timestamp shifted = new Timestamp(ts.getTime() - lag * 1000L);
            shifted.setNanos(ts.getNanos());
            return shifted;
        }
        return v;
    }

    /**
     * 水位时间解析：支持可选的小数秒(最多 9 位)，返回带亚秒精度的 Timestamp。
     *
     * <p>小数秒单独截出来再回填，不交给 SimpleDateFormat：它只认毫秒，"SSSSSS" 会把
     * 123456 当成 123456 毫秒而不是 123.456ms。</p>
     */
    private Timestamp parseWmTimestamp(String v)
    {
        if (StringUtils.isEmpty(v)) return null;
        String s = v.replace('T', ' ').trim();
        int nanos = 0;
        int dot = s.indexOf('.');
        if (dot > 0 && s.substring(0, dot).indexOf(':') > 0)
        {
            String frac = s.substring(dot + 1);
            if (frac.matches("\\d{1,9}"))
            {
                StringBuilder nine = new StringBuilder(frac);
                while (nine.length() < 9) nine.append('0');
                nanos = Integer.parseInt(nine.toString());
                s = s.substring(0, dot);
            }
        }
        java.util.Date d = parseBaseWmTime(s);
        if (d == null) return null;
        Timestamp ts = new Timestamp(d.getTime());
        ts.setNanos(nanos);
        return ts;
    }

    /**
     * 不含小数秒的时间解析(7 种历史格式)。
     *
     * <p>必须整串消费：SimpleDateFormat.parse(String) 只认前缀，短格式会把
     * "2026-11-28 25:00:00" 解析成 "2026-11-28 00:00:00"；默认时区里夏令时跳跃掉
     * 的那一小时(如纽约 03-08 02:30)所有带时间的格式都会失败，随后被 "yyyy-MM-dd"
     * 吃掉前半截，同样静默退化成当日 0 点——水位被拉回 2 小时前、还可能让 maxWm 永远
     * 选不中真实边界。整串不匹配一律返回 null，由调用方保守处理。</p>
     */
    private java.util.Date parseBaseWmTime(String s)
    {
        String[] patterns = { WM_TIME_PATTERN, "yyyy-MM-dd HH:mm", "yyyy-MM-dd", "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd", "yyyyMMddHHmmss", "yyyyMMdd" };
        for (String p : patterns)
        {
            try
            {
                SimpleDateFormat f = new SimpleDateFormat(p);
                f.setLenient(false);
                java.text.ParsePosition pos = new java.text.ParsePosition(0);
                java.util.Date d = f.parse(s, pos);
                if (d != null && pos.getIndex() == s.length()) return d;
            }
            catch (Exception ignore) { /* 该格式不匹配：试下一模式 */ }
        }
        return null;
    }

    /** 小数秒后缀：整秒不带，毫秒对齐 3 位，微秒对齐 6 位，更细 9 位 */
    private String wmFraction(int nanos)
    {
        if (nanos == 0) return "";
        if (nanos % 1_000_000 == 0) return String.format(java.util.Locale.ROOT, ".%03d", nanos / 1_000_000);
        if (nanos % 1_000 == 0) return String.format(java.util.Locale.ROOT, ".%06d", nanos / 1_000);
        return String.format(java.util.Locale.ROOT, ".%09d", nanos);
    }

    /** 水位原始值 → 统一字符串(时间保留亚秒，精确数值去尾零) */
    private String wmToString(Object v)
    {
        if (v == null) return null;
        if (v instanceof Timestamp)
        {
            // 带小数的边界时间必须原样带出：截到秒后下一轮 > 比较会把那一秒的行再搬一遍
            Timestamp ts = (Timestamp) v;
            return new SimpleDateFormat(WM_TIME_PATTERN).format(ts) + wmFraction(ts.getNanos());
        }
        if (v instanceof java.util.Date)
        {
            java.util.Date d = (java.util.Date) v;
            long millis = Math.floorMod(d.getTime(), 1000L);
            return new SimpleDateFormat(WM_TIME_PATTERN).format(d) + wmFraction((int) (millis * 1_000_000L));
        }
        if (v instanceof BigDecimal) return ((BigDecimal) v).toPlainString();
        if (v instanceof java.time.LocalDateTime)
        {
            // 固定到秒：LocalDateTime.toString() 会在秒/分为 0 时省略字段，
            // 存进水位列后看起来像残缺时间，且不同行格式不一致无法肉眼比对
            java.time.LocalDateTime t = (java.time.LocalDateTime) v;
            return t.format(WM_DT_FMT) + wmFraction(t.getNano());
        }
        if (v instanceof java.time.OffsetDateTime)
        {
            java.time.OffsetDateTime t = (java.time.OffsetDateTime) v;
            return t.toLocalDateTime().format(WM_DT_FMT) + wmFraction(t.getNano());
        }
        return String.valueOf(v);
    }

    /** 按类型语义比较水位：负数/0/正数；TIME 精确到亚秒，避免字符串序把 9 判成大于 10 */
    private int cmpWm(String a, String b, String type)
    {
        if (a == null) return b == null ? 0 : -1;
        if (b == null) return 1;
        try
        {
            if ("NUMBER".equals(type)) return new BigDecimal(a).compareTo(new BigDecimal(b));
            if ("TIME".equals(type))
            {
                Timestamp ta = parseWmTimestamp(a);
                Timestamp tb = parseWmTimestamp(b);
                if (ta != null && tb != null) return ta.compareTo(tb);
            }
        }
        catch (Exception e)
        {
            // 解析异常退回字典序，宁可多读不可漏读
            log.warn("[数据映射] 水位比较解析失败，退回字典序: wmType={}", type, e);
        }
        return a.compareTo(b);
    }

    /** 水位比较取最大 */
    private String maxWm(String a, String b, String type)
    {
        if (a == null) return b;
        if (b == null) return a;
        return cmpWm(a, b, type) >= 0 ? a : b;
    }

    /** 水位比较取最小(与 maxWm 同一套类型语义) */
    private String minWm(String a, String b, String type)
    {
        if (a == null) return b;
        if (b == null) return a;
        return cmpWm(a, b, type) <= 0 ? a : b;
    }

    /** 小数秒位数(0=整秒)，决定"退一格"的最小步长 */
    private int wmFractionDigits(String v)
    {
        int dot = v == null ? -1 : v.indexOf('.');
        if (dot < 0) return 0;
        int n = 0;
        for (int i = dot + 1; i < v.length() && Character.isDigit(v.charAt(i)); i++) n++;
        return Math.min(n, 9);
    }

    /**
     * 把水位退到"严格小于它"的最小一档：递增编号按存储的小数位退一格(整型减 1、
     * 10.0 减 0.1、10.50 减 0.01)；时间按存储精度退一格
     * (整秒减 1 秒、毫秒减 1 毫秒、微秒减 1 微秒)。
     * 用于把水位夹在跳过的行、被上限截断的并列值之前；文本列没有这种语义，返回 null 由调用方保守处理。
     */
    private String wmBefore(String value, String type)
    {
        if (StringUtils.isEmpty(value)) return null;
        if ("NUMBER".equals(type))
        {
            try
            {
                BigDecimal v = new BigDecimal(value);
                // 小数位就是该数值可表达的最小步长：减 1 会把 10.0 退到 9.0，
                // 与起点 10.0 比较时被判成"退回了起点"，小数水位会永远推不动
                BigDecimal step = v.scale() > 0 ? BigDecimal.ONE.movePointLeft(v.scale()) : BigDecimal.ONE;
                return v.subtract(step).toPlainString();
            }
            catch (Exception ignore)
            {
                log.warn("[数据映射] 水位数值解析失败，无法回退一档: wmType={}", type, ignore);
                return null;
            }
        }
        if ("TIME".equals(type))
        {
            Timestamp ts = parseWmTimestamp(value);
            if (ts == null) return null;
            int digits = wmFractionDigits(value);
            // 精度越细步子越小：只要让"边界上那一组同值行"重新落进 > 的范围即可
            long stepNanos = digits == 0 ? 1_000_000_000L : digits <= 3 ? 1_000_000L : digits <= 6 ? 1_000L : 1L;
            Timestamp before = Timestamp.from(ts.toInstant().minusNanos(stepNanos));
            String base = new SimpleDateFormat(WM_TIME_PATTERN).format(before);
            return digits == 0 ? base
                    : base + "." + String.format(java.util.Locale.ROOT, "%09d", before.getNanos()).substring(0, digits);
        }
        return null;
    }

    /** 写入前转换单行：优先行转换器(目标列键)，否则按字段映射表映射 */
    private Map<String, Object> transformForWrite(DataMappingRequest request, Map<String, Object> row)
    {
        if (request.getRowTransformer() != null)
        {
            return request.getRowTransformer().apply(row);
        }
        return mapFields(request.getFieldMapping(), row);
    }

    /**
     * 试跑计划：只读校验目标表结构/匹配列/映射列，估算新增与更新行数，不写入任何数据。
     * 与真实写入路径共享 mapFields/匹配键取值逻辑，保证计划与实际执行一致。
     */
    private Map<String, Object> buildDryRunPlan(DataMappingRequest request, List<Map<String, Object>> rows,
                                                Map<String, String> fieldMapping, String operationType, List<String> errors,
                                                SourceInfo dstInfo)
    {
        Map<String, Object> plan = new LinkedHashMap<>();
        String table = request.getTargetTable();
        boolean managedOrg = OrgSyncTargets.isManaged(table);

        // 目标表列信息（不存在则直接报错，试跑不改结构）
        List<Map<String, Object>> colInfos = listTableColumns(request.getTargetSourceName(), request.getTargetDatabase(), table);
        if (colInfos == null || colInfos.isEmpty())
        {
            throw new ServiceException("试跑失败：目标表不存在或无列信息: " + table);
        }
        Set<String> targetCols = new LinkedHashSet<>();
        for (Map<String, Object> c : colInfos)
        {
            Object name = c.get("column_name");
            if (name != null) targetCols.add(String.valueOf(name));
        }
        Set<String> targetColsLower = new HashSet<>();
        for (String c : targetCols) targetColsLower.add(c.toLowerCase());

        // 计划里回显两件事：过滤条件是否生效、主键由谁给值(引擎补雪花ID还是沿用你的映射)
        String idCol = detectIdColumn(colInfos);
        plan.put("idFillColumn", managedOrg ? null : idCol);
        plan.put("filterExpr", StringUtils.trimToNull(request.getFilterExpr()));

        String updateKey = request.getUpdateKey();
        String sourceOutKey = request.getSourceOutKey();
        // 与写入路径一致：updateKey 为空时引擎默认用 outkey 列匹配；逗号分隔即复合键
        String effKey = (updateKey == null || updateKey.isEmpty()) ? "outkey" : updateKey;
        List<String> effKeys = splitKeys(effKey);
        if (effKeys.isEmpty())
        {
            effKeys = Collections.singletonList("outkey");
        }
        boolean keyed = "UPDATE".equals(operationType) || "UPSERT".equals(operationType);
        plan.put("matchKey", keyed ? String.join(", ", effKeys) : null);
        plan.put("matchKeys", keyed ? effKeys : null);
        if (keyed && (updateKey == null || updateKey.isEmpty()))
        {
            errors.add(operationType + " 未指定判重列，将默认用 outkey 列匹配（请在字段映射里勾选主键，其目标列即判重列）");
        }
        for (String k : effKeys)
        {
            if (keyed && !targetColsLower.contains(k.toLowerCase()))
            {
                errors.add("目标表 " + table + " 不存在判重列 " + k + "（执行时会自动建列，但已有行无法被匹配）");
            }
        }

        // 试跑要能回答"真跑时到底走哪条写入路径"：这条以前只在真正执行时打日志，
        // ODKU 快路径静默退化成探测+分批写时，界面上完全看不出来
        if (managedOrg)
        {
            try
            {
                prepareGatewayWriteCtx(request, operationType);
                plan.put("writeStrategy", "经组织域受控同步（仅更新已存在组织，不新建、不复活已删除组织）");
            }
            catch (ServiceException e)
            {
                errors.add("写入策略预判失败: " + e.getMessage());
            }
        }
        else
        {
            try
            {
                WriteCtx wctx = prepareWriteCtx(request, dstInfo, operationType);
                plan.put("writeStrategy", wctx.useOdku
                        ? "ON DUPLICATE KEY UPDATE 单语句成型"
                        : (wctx.keyed ? "批量探测存在性后分别批量 UPDATE/INSERT" : operationType));
            }
            catch (ServiceException e)
            {
                errors.add("写入策略预判失败: " + e.getMessage());
            }
        }

        // 映射为"目标列键"行，收集未知列并提取匹配键值
        List<Map<String, Object>> mappedRows = new ArrayList<>(rows.size());
        Set<String> unknownCols = new LinkedHashSet<>();
        List<List<Object>> keyTuples = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows)
        {
            Map<String, Object> mapped = mapFields(fieldMapping, row);
            mappedRows.add(mapped);
            for (String col : mapped.keySet())
            {
                if (!targetColsLower.contains(col.toLowerCase())) unknownCols.add(col);
            }
            if (keyed)
            {
                // 与写入路径共用键解析：源改名列后自动回退到映射行的判重列
                keyTuples.add(resolveMatchKeys(row, mapped, effKeys, sourceOutKey));
            }
        }
        for (String col : unknownCols)
        {
            errors.add("目标表 " + table + " 不存在映射列: " + col + "（写入将失败）");
        }

        // 源列名写错不会报错，只会让对应目标列静默写成空值——试跑必须点名
        if (fieldMapping != null && !fieldMapping.isEmpty() && !rows.isEmpty())
        {
            Set<String> srcColsLower = new HashSet<>();
            for (String c : rows.get(0).keySet()) srcColsLower.add(String.valueOf(c).toLowerCase());
            for (Map.Entry<String, String> en : fieldMapping.entrySet())
            {
                String src = en.getValue();
                if (src != null && !src.isEmpty() && !srcColsLower.contains(src.toLowerCase()))
                {
                    errors.add("取数结果里没有源列 " + src + "（映射到目标列 " + en.getKey()
                            + " 将取不到值、写入为空）");
                }
            }
        }

        // 必填列覆盖校验：NOT NULL、无默认值、非自增、又没有任何映射给它取值，写进去必被数据库拒绝。
        // 这一步的价值在于"跑 13 万行全失败"变成"试跑一行就知道缺哪列"。组织域受控同步只更新部分字段，不适用。
        if (!managedOrg)
        {
            for (String col : requiredNotCoveredColumns(colInfos, mappedRows, idCol, keyed ? effKeys : null))
            {
                errors.add("目标表 " + table + " 的必填列 " + col + " 没有任何映射给它取值"
                        + "（NOT NULL 且无默认值，写入会被拒绝）：补一条字段映射，或用常量/函数处理给个值");
            }
        }

        // 批量探测已存在匹配键，估算 insert/update 分布
        int insertCount = 0;
        int updateCount = 0;
        Set<String> existingKeys = new HashSet<>();
        boolean allKeysPresent = true;
        for (String k : effKeys)
        {
            if (!targetColsLower.contains(k.toLowerCase())) allKeysPresent = false;
        }
        if (keyed && !keyTuples.isEmpty() && allKeysPresent)
        {
            try (Connection conn = openConnection(request.getTargetSourceName()))
            {
                if (request.getTargetDatabase() != null && !request.getTargetDatabase().isEmpty())
                {
                    conn.setCatalog(request.getTargetDatabase());
                }
                List<List<Object>> nonNull = new ArrayList<>();
                for (List<Object> t : keyTuples) if (t != null) nonNull.add(t);
                for (List<Object> hit : selectExistingKeyTuples(conn, table, effKeys, nonNull))
                {
                    existingKeys.add(tupleDisplay(hit));
                }
            }
            catch (SQLException e)
            {
                log.error("[数据映射] 试跑探测目标匹配键失败: targetTable={}", table, e);
                errors.add("探测目标匹配键失败，请检查目标表配置或稍后重试");
            }
        }

        if (!managedOrg && !"UPDATE".equals(operationType))
        {
            fillGeneratedIds(mappedRows, idCol);
        }

        List<Map<String, Object>> sampleRows = new ArrayList<>();
        int skipCount = 0;
        for (int i = 0; i < mappedRows.size(); i++)
        {
            String action;
            List<Object> keyTuple = keyed && i < keyTuples.size() ? keyTuples.get(i) : null;
            Object keyEcho = keyTuple == null ? null
                    : (keyTuple.size() == 1 ? keyTuple.get(0) : tupleEcho(effKeys, keyTuple));
            if (managedOrg && !keyed)
            {
                action = "SKIP(组织同步仅支持 UPDATE/UPSERT)";
                skipCount++;
            }
            else if (!keyed)
            {
                action = "INSERT";
                insertCount++;
            }
            else if (keyTuple == null)
            {
                action = "SKIP(无匹配键值)";
                skipCount++;
            }
            else if (existingKeys.contains(tupleDisplay(keyTuple)))
            {
                action = "UPDATE";
                updateCount++;
            }
            else if (managedOrg)
            {
                action = "SKIP(目标组织不存在或已删除)";
                skipCount++;
            }
            else if ("UPDATE".equals(operationType))
            {
                // UPDATE 不插新行：目标无此行时实际执行更新 0 行
                action = "SKIP(目标行不存在)";
                skipCount++;
            }
            else
            {
                action = "INSERT";
                insertCount++;
            }
            if (sampleRows.size() < 5)
            {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("action", action);
                s.put("matchKey", keyEcho);
                s.put("row", mappedRows.get(i));
                sampleRows.add(s);
            }
        }

        // 无法取得匹配键值的行在真实执行时按失败处理，试跑必须提前暴露
        int noKeyCount = 0;
        for (List<Object> k : keyTuples) if (k == null) noKeyCount++;
        if (noKeyCount > 0)
        {
            errors.add(noKeyCount + " 行无法取得匹配键值（sourceOutKey 与 " + effKey + " 均取不到），执行将失败");
        }

        String sqlSample;
        if (!managedOrg && !mappedRows.isEmpty())
        {
            List<String> cols = new ArrayList<>(mappedRows.get(0).keySet());
            if ("UPDATE".equals(operationType))
            {
                StringJoiner set = new StringJoiner(", ");
                for (String c : cols) if (!effKeys.contains(c)) set.add(c + " = ?");
                StringJoiner where = new StringJoiner(" AND ");
                for (String k : effKeys) where.add(k + " = ?");
                sqlSample = "UPDATE " + table + " SET " + set + " WHERE " + where;
            }
            else
            {
                sqlSample = buildInsertSql(table, cols);
            }
        }
        else
        {
            sqlSample = null;
        }

        plan.put("dryRun", true);
        plan.put("operationType", operationType);
        plan.put("targetTable", table);
        plan.put("updateKey", keyed ? effKey : null);
        plan.put("targetColumns", new ArrayList<>(targetCols));
        plan.put("rowCount", mappedRows.size());
        plan.put("insertCount", insertCount);
        plan.put("updateCount", updateCount);
        plan.put("skipCount", skipCount);
        plan.put("unknownColumns", new ArrayList<>(unknownCols));
        plan.put("sampleRows", sampleRows);
        plan.put("sqlSample", sqlSample);
        plan.put("successCount", 0);
        plan.put("failCount", 0);
        plan.put("errors", errors);
        plan.put("message", errors.isEmpty()
                ? (managedOrg
                        ? String.format("试跑通过：源 %d 行，将更新 %d / 跳过 %d（经组织域受控同步，未写入）", mappedRows.size(), updateCount, skipCount)
                        : String.format("试跑通过：源 %d 行，将新增 %d / 更新 %d / 跳过 %d（未写入）", mappedRows.size(), insertCount, updateCount, skipCount))
                : "试跑发现 " + errors.size() + " 个问题：" + errors.get(0));
        return plan;
    }

    // ==================== 私有方法 ====================

    private void executeQuery(Connection conn, String sql, SqlExecuteRequest request, SqlExecuteResult result, String dbType) throws SQLException
    {
        boolean hasUserLimit = hasTopClause(sql) || "mysql".equals(dbType) && sql.toUpperCase().contains("LIMIT");
        String execSql = hasUserLimit ? stripTrailingSemicolon(sql) : buildPagedSql(sql, request.getPageNum(), request.getPageSize(), dbType);

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(execSql))
        {
            ResultSetMetaData meta = rs.getMetaData();
            int columnCount = meta.getColumnCount();

            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= columnCount; i++)
            {
                columns.add(meta.getColumnLabel(i));
            }
            result.setColumns(columns);

            List<Map<String, Object>> rows = new ArrayList<>();
            while (rs.next())
            {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columnCount; i++)
                {
                    row.put(meta.getColumnLabel(i), rs.getObject(i));
                }
                rows.add(row);
            }
            result.setRows(rows);
            result.setTotal((long) rows.size());
            result.setSuccess(true);
        }

        if (!hasUserLimit)
        {
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(buildCountSql(sql, dbType)))
            {
                if (rs.next())
                {
                    result.setTotal(rs.getLong(1));
                }
            }
            catch (Exception e)
            {
                log.warn("COUNT查询失败: sourceName={}, databaseName={}",
                        request.getSourceName(), request.getDatabaseName(), e);
            }
        }
    }

    // ==================== 目标端批量写入 ====================

    /** 一轮同步的目标写入上下文(整轮复用，避免逐行元数据/DDL 探测) */
    private static final class WriteCtx
    {
        String table;
        String op;
        boolean keyed;
        boolean mysql;
        boolean autoAdd;
        boolean useOdku;
        /** 判重列原文：逗号分隔即复合键，单键时与 effKeys.get(0) 同值 */
        String effKey;
        /** effKey 拆开去重后的判重列，顺序就是探测与绑参顺序；长度为 1 时走的就是原有单键路径 */
        List<String> effKeys = Collections.singletonList("outkey");
        Set<String> knownCols;
        /** 需要由引擎补雪花ID的主键列名，null=不动主键 */
        String idCol;

        boolean compositeKey()
        {
            return effKeys.size() > 1;
        }
    }

    /** 复合键各列拼成一个集合键的分隔符：编码里不会出现 \1，比用逗号更不容易拼出歧义键 */
    private static final String KEY_TUPLE_SEP = "\u0001";

    /** update_key 拆列：逗号分隔，去空去重(大小写不敏感)，保留书写顺序；保存侧校验与写入路径共用 */
    static List<String> splitKeys(String updateKey)
    {
        List<String> keys = new ArrayList<>();
        if (StringUtils.isEmpty(updateKey))
        {
            return keys;
        }
        for (String part : updateKey.split(","))
        {
            String k = part.trim();
            if (k.isEmpty())
            {
                continue;
            }
            boolean dup = false;
            for (String exist : keys)
            {
                if (exist.equalsIgnoreCase(k))
                {
                    dup = true;
                    break;
                }
            }
            if (!dup)
            {
                keys.add(k);
            }
        }
        return keys;
    }

    /**
     * 一行数据的判重键集合值，与 {@link #probeExistingKeys} 返回的集合同一套口径。
     * 单键时结果与 keyToString 逐字节相同；复合键任一列取不到值即返回 null(该行按取不到键处理)。
     */
    private String tupleKey(Map<String, Object> row, List<String> keyCols)
    {
        if (keyCols.isEmpty())
        {
            return null;
        }
        if (keyCols.size() == 1)
        {
            Object v = valueByCol(row, keyCols.get(0));
            return v == null ? null : keyToString(v);
        }
        StringJoiner joiner = new StringJoiner(KEY_TUPLE_SEP);
        for (String k : keyCols)
        {
            Object v = valueByCol(row, k);
            if (v == null)
            {
                return null;
            }
            joiner.add(keyToString(v));
        }
        return joiner.toString();
    }

    private WriteCtx prepareWriteCtx(DataMappingRequest req, SourceInfo dstInfo, String operationType)
    {
        WriteCtx ctx = new WriteCtx();
        ctx.table = req.getTargetTable();
        ctx.op = operationType;
        ctx.keyed = "UPDATE".equals(operationType) || "UPSERT".equals(operationType);
        ctx.effKey = StringUtils.isEmpty(req.getUpdateKey()) ? "outkey" : req.getUpdateKey().trim();
        List<String> keys = splitKeys(ctx.effKey);
        ctx.effKeys = keys.isEmpty() ? Collections.singletonList("outkey") : keys;
        // 未显式设置时沿用历史行为(自动补列)；配置里新存的值 0=关闭
        ctx.autoAdd = req.getAutoAddColumn() == null || !"0".equals(req.getAutoAddColumn());
        ctx.mysql = "mysql".equals(dbTypeOf(dstInfo));

        List<Map<String, Object>> colInfos = listTableColumns(req.getTargetSourceName(), req.getTargetDatabase(), ctx.table);
        if (colInfos == null || colInfos.isEmpty())
        {
            throw new ServiceException("目标表不存在或无列信息: " + ctx.table);
        }
        ctx.knownCols = new HashSet<>();
        for (Map<String, Object> c : colInfos)
        {
            Object name = c.get("column_name");
            if (name != null) ctx.knownCols.add(String.valueOf(name).toLowerCase());
        }
        ctx.idCol = detectIdColumn(colInfos);

        if (ctx.keyed)
        {
            // 源端主键与判重键按「同序等长」逐列对应；列数不一致时位置关系无从确定，
            // 当场报错而不是退回单列取值——静默少一列会让判重键取到 NULL、整批变成重复插入。
            List<String> srcCols = splitKeys(req.getSourceOutKey());
            if (srcCols.size() > 1 && srcCols.size() != ctx.effKeys.size())
            {
                throw new ServiceException("source_out_key 有 " + srcCols.size() + " 列、update_key 有 "
                        + ctx.effKeys.size() + " 列，两边必须同序等长（判重键逐列取源列值）");
            }
            // 判重列缺失：关闭自动补列时立即报错；开启时留到首批统一补建(每批一次，不再逐行探测)。
            // 复合键的每一列都要单独点名，否则"少配一列"要到写入才以 NULL 不匹配的形式暴露。
            List<String> absent = new ArrayList<>();
            for (String k : ctx.effKeys)
            {
                if (!ctx.knownCols.contains(k.toLowerCase())) absent.add(k);
            }
            if (!absent.isEmpty() && !ctx.autoAdd)
            {
                throw new ServiceException("目标表 " + ctx.table + " 不存在判重列 " + String.join(", ", absent)
                        + "（已关闭自动补列）：请在「字段映射与函数」里勾选主键——该行勾选的目标列就是判重列");
            }
            // ODKU 只在"判重列是唯一单列索引，且除主键外没有别的单列唯一索引"时启用。
            // 早先写成 uniq.size()==1：几乎每张表都带单列主键 id，那个 1 永远凑不齐，
            // UPSERT 快路径就从未生效，每次都退到"批量探测存在性 + 分别 UPDATE/INSERT"。
            // 主键本身可以放心排除：自增主键插入给 NULL 不撞；引擎补的 19 位雪花基本不撞。
            // 真正危险的是别的业务唯一键（如同一料号跨厂区的复合唯一），MySQL 会把冲突引到别的行上。
            // 复合判重键永远不走这条路：uniqueSingleColumns 只收单列唯一索引，复合键命中不了。
            if (!ctx.compositeKey() && "UPSERT".equals(operationType) && ctx.mysql && ctx.knownCols.contains(ctx.effKey.toLowerCase()))
            {
                Set<String> uniq = uniqueSingleColumns(dstInfo, req.getTargetDatabase(), ctx.table);
                String eff = ctx.effKey.toLowerCase();
                if (uniq.contains(eff))
                {
                    Set<String> pkCols = primaryKeyColumns(colInfos);
                    Set<String> others = new HashSet<>(uniq);
                    others.remove(eff);
                    others.removeAll(pkCols);
                    ctx.useOdku = others.isEmpty();
                }
            }
        }
        log.info("[数据映射] 写入策略: {}{}{}，判重列 {}，主键 {}", ctx.op,
                ctx.useOdku ? " → ON DUPLICATE KEY UPDATE 单语句成型" : "",
                ctx.keyed && !ctx.useOdku ? " → 批量探测存在性后分别批量 UPDATE/INSERT" : "",
                ctx.keyed ? ctx.effKey : "-",
                ctx.idCol == null ? "沿用库内取值" : ctx.idCol + "(引擎生成雪花ID)");
        return ctx;
    }

    /** 组织域受控写入的上下文：不探测目标库列元数据，只校验操作类型/判重列/网关装配 */
    private WriteCtx prepareGatewayWriteCtx(DataMappingRequest req, String operationType)
    {
        if (!"UPDATE".equals(operationType) && !"UPSERT".equals(operationType))
        {
            throw new ServiceException("目标表 hr_org 仅支持 UPDATE/UPSERT（经组织域受控同步，不新建组织）");
        }
        WriteCtx ctx = new WriteCtx();
        ctx.table = req.getTargetTable();
        ctx.op = operationType;
        ctx.keyed = true;
        ctx.effKey = StringUtils.isEmpty(req.getUpdateKey()) ? "outkey" : req.getUpdateKey().trim();
        List<String> keys = splitKeys(ctx.effKey);
        ctx.effKeys = keys.isEmpty() ? Collections.singletonList("outkey") : keys;
        if (ctx.effKeys.size() != 1 || !"id".equalsIgnoreCase(ctx.effKeys.get(0)))
        {
            throw new ServiceException("目标表 hr_org 仅支持以 id 作为判重列（请在「字段映射与函数」里勾选主键并映射到 id）");
        }
        if (orgSyncGateway == null)
        {
            throw new ServiceException("组织同步网关未装配，无法写入组织表");
        }
        return ctx;
    }

    private Long resolveRequestOperatorId(DataMappingRequest request)
    {
        if (request != null && request.getOperatorId() != null) return request.getOperatorId();
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (RuntimeException e)
        {
            log.warn("[数据映射] 获取当前登录用户ID失败，按无操作人处理", e);
            return null;
        }
    }

    /**
     * 经组织域受控网关写入一批，返回 {成功, 失败, 跳过}。
     * 不存在/已删除的组织计 skipped（不新建、不复活），错误提示不回显原始 SQL。
     */
    private int[] writeGatewayChunk(IOrgSyncGateway gateway, Long operatorId, List<Map<String, Object>> chunk,
                                    List<String> errors)
    {
        int ok = 0;
        int failed = 0;
        int skipped = 0;
        for (Map<String, Object> row : chunk)
        {
            if (!hasOnlyGatewayCols(row))
            {
                failed++;
                addError(errors, "组织同步存在不支持的映射列（仅支持 id、org_name、parent_id、status）");
                continue;
            }
            Long id = parseLongOrNull(valueByCol(row, "id"));
            if (id == null)
            {
                failed++;
                addError(errors, "组织同步缺少有效的组织ID(id)");
                continue;
            }
            Object parentRaw = valueByCol(row, "parent_id");
            Long parentId = null;
            if (parentRaw != null && !String.valueOf(parentRaw).trim().isEmpty())
            {
                parentId = parseLongOrNull(parentRaw);
                if (parentId == null)
                {
                    failed++;
                    addError(errors, "组织同步失败(组织ID " + id + "): 上级ID(parent_id)不是有效数字");
                    continue;
                }
            }
            Object nameRaw = valueByCol(row, "org_name");
            String orgName = nameRaw == null ? null : String.valueOf(nameRaw).trim();
            Object statusRaw = valueByCol(row, "status");
            String status = statusRaw == null ? null : String.valueOf(statusRaw).trim();
            if (status != null && status.isEmpty()) status = null;
            OrgSyncRow syncRow = new OrgSyncRow(id, orgName, parentId, status);
            try
            {
                OrgSyncOutcome outcome = gateway.syncOrg(syncRow, operatorId);
                if (outcome == OrgSyncOutcome.SKIPPED)
                {
                    skipped++;
                }
                else
                {
                    ok++;
                }
            }
            catch (ServiceException e)
            {
                failed++;
                addError(errors, "组织同步失败(组织ID " + id + "): " + e.getMessage());
            }
            catch (Exception e)
            {
                failed++;
                log.error("[数据映射] 组织域同步失败: orgId={}", id, e);
                addError(errors, "组织同步失败(组织ID " + id + ")，请检查组织数据或稍后重试");
            }
        }
        return new int[]{ok, failed, skipped};
    }

    private boolean hasOnlyGatewayCols(Map<String, Object> row)
    {
        for (String k : row.keySet())
        {
            if (k == null) return false;
            if (!"id".equalsIgnoreCase(k) && !"org_name".equalsIgnoreCase(k)
                    && !"parent_id".equalsIgnoreCase(k) && !"status".equalsIgnoreCase(k))
            {
                return false;
            }
        }
        return true;
    }

    private Long parseLongOrNull(Object v)
    {
        if (v == null) return null;
        if (v instanceof Number) return ((Number) v).longValue();
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try
        {
            return Long.valueOf(s);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 找出需要由引擎生成雪花ID的主键列(单列 bigint 主键，列名以库内元数据为准)。
     *
     * <p>业务实体一律 @TableId(ASSIGN_ID)，而引擎走原生 JDBC 不经过 MyBatis-Plus，
     * 不显式给值就会落到库内自增序列上，同一张表出现"页面新增是雪花、同步进来是 1/2/3"两套 ID。</p>
     */
    private String detectIdColumn(List<Map<String, Object>> colInfos)
    {
        if (colInfos == null || !cfg().fillSnowflakeId()) return null;
        List<String> pri = new ArrayList<>();
        Map<String, String> typeByName = new HashMap<>();
        for (Map<String, Object> c : colInfos)
        {
            Object n = c.get("column_name");
            if (n == null) continue;
            String name = String.valueOf(n);
            typeByName.put(name.toLowerCase(), lowerStr(c.get("data_type")));
            if ("PRI".equalsIgnoreCase(lowerStr(c.get("column_key")))) pri.add(name);
        }
        String cand = pri.size() == 1 ? pri.get(0) : (pri.isEmpty() && typeByName.containsKey("id") ? "id" : null);
        if (cand == null) return null;
        // int 放不下 19 位雪花；非整型主键(业务码)一律不动
        String type = typeByName.get(cand.toLowerCase());
        return "bigint".equals(type) ? cand : null;
    }

    /** 目标表的主键列名集合；ODKU 快路径判定里主键不算「其它唯一索引」 */
    private static Set<String> primaryKeyColumns(List<Map<String, Object>> colInfos)
    {
        Set<String> pk = new HashSet<>();
        if (colInfos == null) return pk;
        for (Map<String, Object> c : colInfos)
        {
            Object n = c.get("column_name");
            Object k = c.get("column_key");
            if (n != null && k != null && "PRI".equalsIgnoreCase(String.valueOf(k)))
            {
                pk.add(String.valueOf(n).toLowerCase());
            }
        }
        return pk;
    }

    /**
     * 目标表上「必须由写入方给值」的列：NOT NULL、无默认值、库和引擎都不会自己填。
     *
     * <p>排除三类不需要映射的列：生成列(库按表达式算)、自增列(库自己发号)、
     * detectIdColumn 认定的那个主键(写入路径补雪花ID)——判据与执行期共用一份，不另立口径。
     * 非 MySQL 的库种拿不到 COLUMN_DEFAULT/EXTRA，返回 null 表示判不了，
     * 调用方不得把 null 当空清单。</p>
     */
    @Override
    public List<String> requiredInputColumns(String sourceName, String databaseName, String tableName)
    {
        SourceInfo si = loadSource(sourceName);
        if (si == null || !"mysql".equals(dbTypeOf(si))) return null;
        List<Map<String, Object>> cols = listTableColumns(sourceName, databaseName, tableName);
        if (cols == null || cols.isEmpty()) return null;
        boolean judgeable = false;
        for (Map<String, Object> c : cols)
        {
            if (c.containsKey("is_nullable") && StringUtils.isNotEmpty(lowerStr(c.get("is_nullable"))))
            {
                judgeable = true;
                break;
            }
        }
        if (!judgeable) return null;
        String idCol = detectIdColumn(cols);
        List<String> out = new ArrayList<>();
        for (Map<String, Object> c : cols)
        {
            Object n = c.get("column_name");
            if (n == null) continue;
            String name = String.valueOf(n);
            if (!"NO".equalsIgnoreCase(lowerStr(c.get("is_nullable")))) continue;
            if (c.get("column_default") != null) continue;
            String extra = lowerStr(c.get("extra"));
            if (extra.contains("generated") || extra.contains("auto_increment")) continue;
            if (idCol != null && idCol.equalsIgnoreCase(name)) continue;
            out.add(name);
        }
        return out;
    }

    private String lowerStr(Object o)
    {
        return o == null ? "" : String.valueOf(o).toLowerCase();
    }

    /** 新增行补雪花主键；映射里已显式给了主键值则尊重配置，不覆盖 */
    private void fillGeneratedIds(List<Map<String, Object>> rows, String idCol)
    {
        if (idCol == null || rows.isEmpty()) return;
        for (Map<String, Object> r : rows)
        {
            boolean supplied = false;
            for (String k : r.keySet())
            {
                if (k.equalsIgnoreCase(idCol)) { supplied = true; break; }
            }
            if (!supplied) r.put(idCol, IdWorker.getId());
        }
    }

    /** 更新已有行绝不写主键：判重键对了也不能把别人的 id 改掉；主键恰为判重列时保留下来供 WHERE 绑定 */
    private void stripGeneratedId(List<Map<String, Object>> rows, String idCol, List<String> keyCols)
    {
        if (idCol == null) return;
        if (keyCols != null)
        {
            for (String k : keyCols)
            {
                if (idCol.equalsIgnoreCase(k)) return;
            }
        }
        for (Map<String, Object> r : rows)
        {
            Iterator<String> it = r.keySet().iterator();
            while (it.hasNext())
            {
                if (it.next().equalsIgnoreCase(idCol)) { it.remove(); break; }
            }
        }
    }

    /**
     * 写入一批(已完成字段映射/函数转换、键值已补齐的目标列键行)。
     *
     * @return int[]{successCount, failCount}
     */
    private int[] writeMappedChunk(Connection conn, WriteCtx ctx, List<Map<String, Object>> rows, List<String> errors) throws SQLException
    {
        int[] counters = new int[]{0, 0};
        // 每批一次列校验/补列：批首无未提交数据，DDL 的隐式提交不会影响事务语义
        Set<String> cols = new LinkedHashSet<>();
        for (Map<String, Object> r : rows) cols.addAll(r.keySet());
        ensureColumns(conn, ctx, cols, errors);
        if (cols.isEmpty()) return counters;

        if (ctx.useOdku)
        {
            fillGeneratedIds(rows, ctx.idCol);
            groupAndWrite(conn, ctx, rows, counters, errors, true, false);
            return counters;
        }
        if ("UPDATE".equals(ctx.op))
        {
            stripGeneratedId(rows, ctx.idCol, ctx.effKeys);
            groupAndWrite(conn, ctx, rows, counters, errors, false, true);
            return counters;
        }
        if ("UPSERT".equals(ctx.op))
        {
            Set<String> existing = probeExistingKeys(conn, ctx.table, ctx.effKeys, rows);
            List<Map<String, Object>> toUpdate = new ArrayList<>();
            List<Map<String, Object>> toInsert = new ArrayList<>();
            for (Map<String, Object> r : rows)
            {
                String tk = tupleKey(r, ctx.effKeys);
                if (tk != null && existing.contains(tk)) toUpdate.add(r);
                else toInsert.add(r);
            }
            stripGeneratedId(toUpdate, ctx.idCol, ctx.effKeys);
            fillGeneratedIds(toInsert, ctx.idCol);
            groupAndWrite(conn, ctx, toUpdate, counters, errors, false, true);
            groupAndWrite(conn, ctx, toInsert, counters, errors, false, false);
            return counters;
        }
        fillGeneratedIds(rows, ctx.idCol);
        groupAndWrite(conn, ctx, rows, counters, errors, false, false);
        return counters;
    }

    /**
     * 按"列签名"分组后成批提交：同组共用一份 PreparedStatement，一次 addBatch/executeBatch。
     *
     * @param odku   使用 INSERT ... ON DUPLICATE KEY UPDATE
     * @param update 使用 UPDATE ... WHERE 判重列 = ?
     */
    private void groupAndWrite(Connection conn, WriteCtx ctx, List<Map<String, Object>> rows, int[] counters,
                               List<String> errors, boolean odku, boolean update) throws SQLException
    {
        if (rows.isEmpty()) return;
        LinkedHashMap<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> r : rows)
        {
            groups.computeIfAbsent(String.join(",", r.keySet()), k -> new ArrayList<>()).add(r);
        }
        boolean supportsSavepoint;
        try { supportsSavepoint = conn.getMetaData().supportsSavepoints(); }
        catch (SQLException e)
        {
            log.warn("[数据映射] 读取保存点支持能力失败，按不支持处理: targetTable={}", ctx.table, e);
            supportsSavepoint = false;
        }

        for (Map.Entry<String, List<Map<String, Object>>> ge : groups.entrySet())
        {
            List<Map<String, Object>> group = ge.getValue();
            List<String> cols = new ArrayList<>(group.get(0).keySet());
            // 判重列在映射里可能写成另一种大小写(如 Src_Key)，SQL 标识符不区分大小写但 Map 的键区分，
            // 统一用行内实际出现的那个拼法，否则绑定时取不到值、WHERE 判重列 = NULL 会"更新 0 行还算成功"
            List<String> keyNames = actualCols(cols, ctx.effKeys);
            String sql = update ? buildUpdateSql(ctx.table, cols, keyNames)
                    : (odku ? buildOdkuSql(ctx.table, cols, keyNames, ctx.idCol) : buildInsertSql(ctx.table, cols));

            if (!supportsSavepoint)
            {
                // 无法安全回滚部分写入，退回逐行(影响行数按操作类型精确判定)
                int zeroFailed = 0;
                for (Map<String, Object> r : group)
                {
                    try
                    {
                        int affected = writeSingle(conn, ctx, cols, r, update, odku, keyNames);
                        if (isRowWriteSuccess(affected, update, odku))
                        {
                            counters[0]++;
                        }
                        else
                        {
                            counters[1]++;
                            zeroFailed++;
                        }
                    }
                    catch (Exception e) { counters[1]++; addWriteError(errors, ctx.table, "目标表写入失败，请检查字段映射或稍后重试", e); }
                }
                addZeroAffectedSummary(errors, zeroFailed, update, odku);
                continue;
            }

            Savepoint sp = conn.setSavepoint();
            boolean batchOk = false;
            try (PreparedStatement ps = conn.prepareStatement(sql))
            {
                for (Map<String, Object> r : group)
                {
                    bindRow(ps, cols, r, update ? keyNames : null);
                    ps.addBatch();
                }
                int[] rc = ps.executeBatch();
                if (rc == null || rc.length != group.size())
                {
                    // 驱动未逐行回报影响行数时不能猜成功：回滚本批并退回逐行写，由 executeUpdate 精确计数
                    log.warn("[数据映射] 批量返回行数与提交行数不一致，退回逐行写入: targetTable={}, expected={}, actual={}",
                            ctx.table, group.size(), rc == null ? "null" : rc.length);
                    try { conn.rollback(sp); } catch (SQLException ignore)
                    {
                        log.warn("[数据映射] 回滚保存点失败，保留原始批次判定: targetTable={}", ctx.table, ignore);
                    }
                }
                else
                {
                    int ok = 0;
                    for (int x : rc)
                    {
                        if (isRowWriteSuccess(x, update, odku)) ok++;
                    }
                    counters[0] += ok;
                    counters[1] += group.size() - ok;
                    addZeroAffectedSummary(errors, group.size() - ok, update, odku);
                    batchOk = true;
                }
            }
            catch (SQLException batchErr)
            {
                // 回滚该批已部分写入的行，避免退化逐行时重复插入
                try { conn.rollback(sp); } catch (SQLException ignore)
                {
                    log.warn("[数据映射] 回滚保存点失败，保留原始写入异常: targetTable={}", ctx.table, ignore);
                }
                addWriteError(errors, ctx.table, "批量提交失败已退化逐行，请检查字段映射或稍后重试", batchErr);
            }
            finally
            {
                if (batchOk) { try { conn.releaseSavepoint(sp); } catch (SQLException ignore)
                {
                    log.warn("[数据映射] 释放保存点失败: targetTable={}", ctx.table, ignore);
                } }
            }

            if (!batchOk)
            {
                int zeroFailed = 0;
                for (Map<String, Object> r : group)
                {
                    try
                    {
                        int affected = writeSingle(conn, ctx, cols, r, update, odku, keyNames);
                        if (isRowWriteSuccess(affected, update, odku))
                        {
                            counters[0]++;
                        }
                        else
                        {
                            counters[1]++;
                            zeroFailed++;
                        }
                    }
                    catch (Exception e) { counters[1]++; addWriteError(errors, ctx.table, "目标表写入失败，请检查字段映射或稍后重试", e); }
                }
                addZeroAffectedSummary(errors, zeroFailed, update, odku);
            }
        }
    }

    /**
     * 绑定一行参数。UPDATE 的判重列只出现在 WHERE(按 keyNames 顺序置于末尾)，因此绑定时跳过它们在 SET 中的位置；
     * INSERT / ODKU 按列顺序全量绑定。
     */
    private void bindRow(PreparedStatement ps, List<String> cols, Map<String, Object> row, List<String> trailingKeys) throws SQLException
    {
        int idx = 1;
        for (String col : cols)
        {
            if (trailingKeys != null && trailingKeys.contains(col)) continue;
            ps.setObject(idx++, row.get(col));
        }
        if (trailingKeys != null)
        {
            for (String k : trailingKeys)
            {
                ps.setObject(idx++, row.get(k));
            }
        }
    }

    private int writeSingle(Connection conn, WriteCtx ctx, List<String> cols, Map<String, Object> row,
                            boolean update, boolean odku, List<String> keyNames) throws SQLException
    {
        String sql = update ? buildUpdateSql(ctx.table, cols, keyNames)
                : (odku ? buildOdkuSql(ctx.table, cols, keyNames, ctx.idCol) : buildInsertSql(ctx.table, cols));
        try (PreparedStatement ps = conn.prepareStatement(sql))
        {
            bindRow(ps, cols, row, update ? keyNames : null);
            return ps.executeUpdate();
        }
    }

    /** 单行写入是否真正生效：UPDATE/INSERT 影响 0 行即未命中；ODKU 的 0 表示匹配未变化，算成功 */
    private boolean isRowWriteSuccess(int affected, boolean update, boolean odku)
    {
        if (affected == Statement.SUCCESS_NO_INFO) return true;
        if (affected == Statement.EXECUTE_FAILED) return false;
        if (update) return affected > 0;
        if (odku) return affected >= 0;
        return affected > 0;
    }

    private void addZeroAffectedSummary(List<String> errors, int failed, boolean update, boolean odku)
    {
        if (failed <= 0) return;
        String msg;
        if (update)
        {
            msg = "有 " + failed + " 行未匹配到目标行(判重键不存在)，未更新任何数据";
        }
        else if (odku)
        {
            msg = "有 " + failed + " 行写入未生效(影响行数为 0)";
        }
        else
        {
            msg = "有 " + failed + " 行写入影响行数为 0";
        }
        addError(errors, msg);
    }

    /** cols 中与 col 只区分大小写的那个实际拼法；一个都没有时原样返回 */
    private String actualCol(List<String> cols, String col)
    {
        if (col == null) return null;
        for (String c : cols)
        {
            if (c.equalsIgnoreCase(col)) return c;
        }
        return col;
    }

    /** 逐判重列取行内实际拼法，顺序与 ctx.effKeys 一致 */
    private List<String> actualCols(List<String> cols, List<String> keyCols)
    {
        List<String> names = new ArrayList<>(keyCols.size());
        for (String k : keyCols)
        {
            names.add(actualCol(cols, k));
        }
        return names;
    }

    /** UPDATE 语句：判重列只出现在 WHERE(多列以 AND 连接)，不参与 SET */
    private String buildUpdateSql(String tableName, List<String> cols, List<String> keyCols)
    {
        StringJoiner set = new StringJoiner(", ");
        for (String c : cols)
        {
            if (!keyCols.contains(c)) set.add(c + " = ?");
        }
        if (set.length() == 0)
        {
            // 判重列之外一个可写列都没有——过去直接拼出 "SET  WHERE" 抛 MySQL 语法错误，
            // 排错时完全看不出真正的原因是映射列没取到值。这里换成能读懂的一句话。
            throw new ServiceException("更新集为空：目标表 " + tableName + " 除判重列 " + String.join(", ", keyCols)
                    + " 外没有任何取到值的映射列。请检查「字段映射与函数」各行的源字段是否存在于取数结果"
                    + "（源列名写错时该列会被跳过、不会写入，整行就只剩判重列）");
        }
        StringJoiner where = new StringJoiner(" AND ");
        for (String k : keyCols)
        {
            where.add(k + " = ?");
        }
        return "UPDATE " + tableName + " SET " + set + " WHERE " + where;
    }

    /**
     * MySQL 单语句 UPSERT：判重列已在唯一索引上，冲突即更新。
     * 键列与主键都不进更新集——否则冲突行的 id 会被本次新造的雪花值改掉，历史引用全部失效。
     */
    private String buildOdkuSql(String tableName, List<String> cols, List<String> keyCols, String idCol)
    {
        String insertSql = buildInsertSql(tableName, cols);
        StringJoiner upd = new StringJoiner(", ");
        for (String c : cols)
        {
            if (keyCols.contains(c)) continue;
            if (idCol != null && c.equalsIgnoreCase(idCol)) continue;
            upd.add(c + " = VALUES(" + c + ")");
        }
        if (upd.length() == 0) return insertSql;
        return insertSql + " ON DUPLICATE KEY UPDATE " + upd;
    }

    /**
     * 批量探测目标已存在的判重键值(替代旧实现的每行一次 SELECT COUNT(*))。
     * 每 500 个键一次查询，键值全部走绑定参数。
     *
     * <p>复合键拼成 {@code (a = ? AND b = ?) OR (a = ? AND b = ?)} 而不是
     * {@code (a,b) IN ((?,?),…)}：行构造器的 IN 只有较新的 MySQL 优化器能走索引，
     * 且 SQL Server 目标端直接语法不通；等值 AND 串起来在任何目标库都能用唯一索引做 range。</p>
     */
    private Set<String> probeExistingKeys(Connection conn, String tableName, List<String> keyCols, List<Map<String, Object>> rows)
    {
        Set<String> found = new HashSet<>();
        List<List<Object>> keys = new ArrayList<>();
        for (Map<String, Object> r : rows)
        {
            List<Object> tuple = new ArrayList<>(keyCols.size());
            boolean complete = true;
            for (String k : keyCols)
            {
                Object v = valueByCol(r, k);
                if (v == null)
                {
                    complete = false;
                    break;
                }
                tuple.add(v);
            }
            if (complete) keys.add(tuple);
        }
        try
        {
            for (List<Object> hit : selectExistingKeyTuples(conn, tableName, keyCols, keys))
            {
                found.add(tupleToString(hit));
            }
        }
        catch (SQLException e)
        {
            // 探测失败不能误判为"都不存在"(会造成重复插入)，直接让本批失败
            log.error("探测目标判重键失败: targetTable={}", tableName, e);
            throw new ServiceException("探测目标判重键失败，请检查目标表配置或稍后重试");
        }
        return found;
    }

    /**
     * 按判重键批量查回目标库已存在的键组，每行是与 keyCols 同序的键值列表；任一列为 NULL 的行不算命中。
     *
     * <p>每 500 个键一次查询，键值全部走绑定参数。复合键拼成 {@code (a = ? AND b = ?) OR (…)}
     * 而不是 {@code (a,b) IN ((?,?),…)}：行构造器的 IN 只有较新的 MySQL 优化器能走索引，
     * 且 SQL Server 目标端直接语法不通；等值 AND 在任何目标库都能用唯一索引做 range。</p>
     */
    private List<List<Object>> selectExistingKeyTuples(Connection conn, String tableName,
                                                       List<String> keyCols, List<List<Object>> tuples) throws SQLException
    {
        List<List<Object>> hits = new ArrayList<>();
        if (tuples.isEmpty())
        {
            return hits;
        }
        int chunk = 500;
        for (int i = 0; i < tuples.size(); i += chunk)
        {
            List<List<Object>> part = tuples.subList(i, Math.min(i + chunk, tuples.size()));
            try (PreparedStatement ps = conn.prepareStatement(keyProbeSql(tableName, keyCols, part.size())))
            {
                int idx = 1;
                for (List<Object> tuple : part)
                {
                    for (Object v : tuple) ps.setObject(idx++, v);
                }
                try (ResultSet rs = ps.executeQuery())
                {
                    while (rs.next())
                    {
                        List<Object> hit = new ArrayList<>(keyCols.size());
                        boolean complete = true;
                        for (int n = 1; n <= keyCols.size(); n++)
                        {
                            Object v = rs.getObject(n);
                            if (v == null)
                            {
                                complete = false;
                                break;
                            }
                            hit.add(v);
                        }
                        if (complete) hits.add(hit);
                    }
                }
            }
        }
        return hits;
    }

    /** 判重键探测 SQL：单键就是原来的 {@code WHERE k IN (?,?,…)}，复合键按列 AND 成组再 OR */
    private String keyProbeSql(String tableName, List<String> keyCols, int tupleCount)
    {
        if (keyCols.size() == 1)
        {
            String keyCol = keyCols.get(0);
            StringJoiner ph = new StringJoiner(", ");
            for (int n = 0; n < tupleCount; n++) ph.add("?");
            return "SELECT " + keyCol + " FROM " + tableName + " WHERE " + keyCol + " IN (" + ph + ")";
        }
        StringJoiner or = new StringJoiner(" OR ");
        for (int n = 0; n < tupleCount; n++)
        {
            StringJoiner and = new StringJoiner(" AND ", "(", ")");
            for (String k : keyCols) and.add(k + " = ?");
            or.add(and.toString());
        }
        return "SELECT " + String.join(", ", keyCols) + " FROM " + tableName + " WHERE " + or;
    }

    /** 探测结果侧的键组拼串，与 {@link #tupleKey} 同一套 wmToString 口径 */
    private String tupleToString(List<Object> tuple)
    {
        StringJoiner joiner = new StringJoiner(KEY_TUPLE_SEP);
        for (Object v : tuple) joiner.add(wmToString(v));
        return joiner.toString();
    }

    /** 试跑估算侧的键组拼串：沿用该路径原有的 String.valueOf 口径，单键时与改动前同一个值 */
    private String tupleDisplay(List<Object> tuple)
    {
        StringJoiner joiner = new StringJoiner(KEY_TUPLE_SEP);
        for (Object v : tuple) joiner.add(String.valueOf(v));
        return joiner.toString();
    }

    /** 复合键在试跑结果里的可读回显（仅用于给人看，匹配一律走 {@link #tupleDisplay}） */
    private String tupleEcho(List<String> keyCols, List<Object> tuple)
    {
        StringJoiner joiner = new StringJoiner(", ");
        for (int i = 0; i < keyCols.size() && i < tuple.size(); i++)
        {
            joiner.add(keyCols.get(i) + "=" + tuple.get(i));
        }
        return joiner.toString();
    }

    /**
     * 目标表必填列里"没有任何一行取到值"的列。
     *
     * <p>排除三类无需映射就有值的列：自增主键、有默认值的列、以及引擎自己会写值的
     * 雪花主键与判重列。</p>
     */
    private List<String> requiredNotCoveredColumns(List<Map<String, Object>> colInfos, List<Map<String, Object>> rows,
                                                   String idCol, List<String> keyCols)
    {
        List<String> required = new ArrayList<>();
        for (Map<String, Object> c : colInfos)
        {
            Object n = c.get("column_name");
            if (n == null) continue;
            String name = String.valueOf(n);
            if (!"NO".equalsIgnoreCase(lowerStr(c.get("is_nullable")))) continue;
            if (c.get("column_default") != null) continue;
            if (lowerStr(c.get("extra")).contains("auto_increment")) continue;
            if (idCol != null && idCol.equalsIgnoreCase(name)) continue;
            if (keyCols != null)
            {
                boolean isKey = false;
                for (String k : keyCols)
                {
                    if (k.equalsIgnoreCase(name)) { isKey = true; break; }
                }
                if (isKey) continue;
            }
            boolean covered = !rows.isEmpty();
            for (Map<String, Object> r : rows)
            {
                if (valueByCol(r, name) == null) { covered = false; break; }
            }
            if (!covered) required.add(name);
        }
        return required;
    }

    /** 按列名取值(大小写不敏感，与写入绑定时同一套匹配规则) */
    private Object valueByCol(Map<String, Object> row, String col)
    {
        if (row.containsKey(col)) return row.get(col);
        for (Map.Entry<String, Object> e : row.entrySet())
        {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(col)) return e.getValue();
        }
        return null;
    }

    /** 键值字符串化要与探测结果同一套规则，否则时间/数值类型永远匹配不上 */
    private String keyToString(Object v)
    {
        return wmToString(v);
    }

    /** 整批列校验：缺失列一次性补齐(或按配置直接报错终止)，杜绝逐行 DatabaseMetaData 探测 */
    private void ensureColumns(Connection conn, WriteCtx ctx, Set<String> cols, List<String> errors)
    {
        List<String> missing = new ArrayList<>();
        for (String c : cols)
        {
            if (!ctx.knownCols.contains(c.toLowerCase())) missing.add(c);
        }
        if (missing.isEmpty()) return;
        if (!ctx.autoAdd)
        {
            throw new ServiceException("目标表 " + ctx.table + " 缺少映射列: " + String.join(", ", missing)
                    + "（已关闭自动补列；请修正字段映射的目标列名，或开启\"目标表缺列自动补列\"）");
        }
        for (String c : missing)
        {
            ensureColumn(conn, ctx, c);
        }
        log.warn("[自动建列] 目标表 {} 本次补建 {} 列: {}", ctx.table, missing.size(), String.join(", ", missing));
    }

    /**
     * 补列(幂等)：在当前写入连接上执行。调用点固定在一批的开头，此时连接上没有未提交数据，
     * DDL 触发的隐式提交不会破坏分批事务；并发下可能已被别人建好，忽略 Duplicate column。
     */
    private void ensureColumn(Connection conn, WriteCtx ctx, String columnName)
    {
        String col = validateColumnName(columnName);
        String sql = "ALTER TABLE " + ctx.table + " ADD COLUMN " + col + " VARCHAR(200) DEFAULT NULL";
        try (Statement stmt = conn.createStatement())
        {
            stmt.executeUpdate(sql);
            ctx.knownCols.add(col.toLowerCase());
        }
        catch (SQLException e)
        {
            String m = String.valueOf(e.getMessage());
            if (m.contains("Duplicate column") || m.contains("already exists"))
            {
                ctx.knownCols.add(col.toLowerCase());
                return;
            }
            log.error("[自动建列] 补列失败: targetTable={}, column={}", ctx.table, col, e);
            throw new ServiceException("自动补列失败，请检查目标表结构或联系管理员");
        }
    }

    /** 构建 INSERT 语句(列顺序固定) */
    private String buildInsertSql(String tableName, List<String> cols)
    {
        StringJoiner colJoiner = new StringJoiner(", ");
        StringJoiner valJoiner = new StringJoiner(", ");
        for (String col : cols) { colJoiner.add(col); valJoiner.add("?"); }
        return "INSERT INTO " + tableName + " (" + colJoiner + ") VALUES (" + valJoiner + ")";
    }

    /** 按已确定列顺序逐行插入(用于批量失败后的兜底) */
    private void executeInsertByCols(Connection conn, String tableName, List<String> cols, Map<String, Object> mapped) throws SQLException
    {
        try (PreparedStatement ps = conn.prepareStatement(buildInsertSql(tableName, cols)))
        {
            int idx = 1;
            for (String col : cols) { ps.setObject(idx++, mapped.get(col)); }
            ps.executeUpdate();
        }
    }

    /** 错误明细收集：限制最大长度，避免大数据量时日志膨胀 */
    private void addError(List<String> errors, String msg)
    {
        if (errors.size() < 200) { errors.add(msg); }
    }

    /** 写入失败收集：回显前端的是不含表名/DB 明细的通用提示，原始异常连同目标表只进日志 */
    private void addWriteError(List<String> errors, String tableName, String message, Throwable cause)
    {
        if (errors.size() < 200)
        {
            log.warn("[数据映射] {}: targetTable={}", message, tableName, cause);
        }
        addError(errors, message);
    }

    /**
     * 匹配键解析：逐判重列取值，优先源端业务主键(sourceOutKey 同序拆出的那一列，取原始行列)；
     * 行转换器改名列导致原始列缺失时，回退到映射后目标行的该列。任一列取不到值即整体返回 null，
     * 调用方必须按失败处理，禁止静默跳过再计成功。
     *
     * <p>单判重列时与改动前逐字节同路：sourceOutKey 只有一列、回退也只有一列。</p>
     */
    private List<Object> resolveMatchKeys(Map<String, Object> row, Map<String, Object> mappedRow,
                                          List<String> keyCols, String sourceOutKey)
    {
        List<String> srcCols = splitKeys(sourceOutKey);
        boolean byPos = srcCols.size() == keyCols.size();
        List<Object> values = new ArrayList<>(keyCols.size());
        for (int i = 0; i < keyCols.size(); i++)
        {
            Object v = null;
            boolean found = false;
            if (byPos)
            {
                String sc = srcCols.get(i);
                if (hasCol(row, sc))
                {
                    v = valueByCol(row, sc);
                    found = true;
                }
            }
            if (!found && hasCol(mappedRow, keyCols.get(i)))
            {
                v = valueByCol(mappedRow, keyCols.get(i));
            }
            if (v == null)
            {
                return null;
            }
            values.add(v);
        }
        return values;
    }

    /** 列名是否存在(大小写不敏感)：与 valueByCol 同一套规则，避免"列存在但取不到值"被误判成列缺失 */
    private boolean hasCol(Map<String, Object> row, String col)
    {
        if (row == null || col == null) return false;
        if (row.containsKey(col)) return true;
        for (String k : row.keySet())
        {
            if (k != null && k.equalsIgnoreCase(col)) return true;
        }
        return false;
    }

    private Map<String, Object> mapFields(Map<String, String> fieldMapping, Map<String, Object> row)    {
        Map<String, Object> result = new LinkedHashMap<>();
        if (fieldMapping == null || fieldMapping.isEmpty())
        {
            return new LinkedHashMap<>(row);
        }
        for (Map.Entry<String, String> entry : fieldMapping.entrySet())
        {
            String targetCol = entry.getKey();
            String sourceCol = entry.getValue();
            if (targetCol == null || targetCol.isEmpty())
            {
                continue;
            }
            if (hasCol(row, sourceCol))
            {
                result.put(targetCol, valueByCol(row, sourceCol));
            }
        }
        return result;
    }

    /**
     * 用参数值填充 #{param}。
     *
     * <p>数值/布尔按字面量拼入，字符串一律加引号并翻倍内部单引号。旧实现把
     * String.valueOf(value) 原样拼进 SQL，参数里带一个引号就能改写整条语句的形状；
     * 而这些参数来自前端「参数」面板与调度配置，属于外部输入，只能当"值"不能当"片段"。</p>
     *
     * <p>代价：#{param} 只能用在值位置（等值/比较/IN 的元素），不能再拼表名、列名或 LIMIT。
     * 现网 25 个 SQL 视图与 12 个模板均未使用占位符，所以没有既有配置会被这次收紧打断。</p>
     */
    private String resolveSql(String sql, Map<String, Object> params)
    {
        if (sql == null || params == null || params.isEmpty() || sql.indexOf("#{") < 0)
        {
            return sql;
        }
        Matcher matcher = PARAM_PATTERN.matcher(sql);
        StringBuilder sb = new StringBuilder(sql.length() + 32);
        while (matcher.find())
        {
            String key = matcher.group(1);
            if (!params.containsKey(key))
            {
                throw new ServiceException("SQL 参数未赋值: " + key);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(toSqlLiteral(params.get(key))));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 标量 → SQL 字面量。反斜杠与控制字符直接拒绝：MySQL 会把它们当转义入口，
     * 一旦放进字符串里就无法保证引号形状，宁可报错也不要猜。
     */
    private String toSqlLiteral(Object value)
    {
        if (value == null)
        {
            return "NULL";
        }
        if (value instanceof Number || value instanceof Boolean)
        {
            return String.valueOf(value);
        }
        if (value instanceof java.util.Date)
        {
            return "'" + new SimpleDateFormat(WM_TIME_PATTERN).format((java.util.Date) value) + "'";
        }
        if (value instanceof java.time.temporal.Temporal)
        {
            return "'" + WM_DT_FMT.format((java.time.temporal.Temporal) value) + "'";
        }
        String s = String.valueOf(value);
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (c == '\\' || (c < ' ' && c != '\t'))
            {
                throw new ServiceException("SQL 参数值含反斜杠或控制字符，无法安全拼接: " + preview(s));
            }
        }
        return "'" + s.replace("'", "''") + "'";
    }

    /** 报错信息里只带回必要上下文，不整段复述用户输入 */
    private String preview(String s)
    {
        return s.length() <= 40 ? s : s.substring(0, 40) + "...";
    }

    private String buildPagedSql(String sql, int pageNum, int pageSize, String dbType)
    {
        int offset = (pageNum - 1) * pageSize;
        if ("sqlserver".equals(dbType))
        {
            String innerSql = removeTopClause(stripTrailingSemicolon(sql));
            if (!containsOrderBy(innerSql))
            {
                innerSql = innerSql + " ORDER BY 1";
            }
            return innerSql + " OFFSET " + offset + " ROWS FETCH NEXT " + pageSize + " ROWS ONLY";
        }
        else
        {
            return stripTrailingSemicolon(sql) + " LIMIT " + offset + ", " + pageSize;
        }
    }

    private boolean hasTopClause(String sql)
    {
        return sql.toUpperCase().matches("(?s)\\s*SELECT\\s+(DISTINCT\\s+)?TOP\\s*\\(?\\d+\\)?.*");
    }

    private String removeTopClause(String sql)
    {
        return sql.replaceAll("(?i)(\\bSELECT\\s+)TOP\\s*\\(?\\d+\\)?\\s*(PERCENT\\s+)?", "$1");
    }

    private boolean containsOrderBy(String sql)
    {
        String upper = sql.toUpperCase();
        int idx = upper.lastIndexOf("ORDER BY");
        if (idx < 0) return false;
        String afterOrderBy = upper.substring(idx + "ORDER BY".length());
        int depth = 0;
        for (char c : afterOrderBy.toCharArray())
        {
            if (c == '(') depth++;
            else if (c == ')') depth--;
            if (depth < 0) return false;
        }
        return true;
    }

    private String stripTrailingSemicolon(String sql)
    {
        return sql.trim().replaceAll(";+\\s*$", "");
    }

    private String buildCountSql(String sql, String dbType)
    {
        String baseSql = stripTrailingSemicolon(sql);
        if (containsOrderBy(baseSql))
        {
            String upperSql = baseSql.toUpperCase();
            int orderByIdx = upperSql.lastIndexOf("ORDER BY");
            baseSql = baseSql.substring(0, orderByIdx).trim();
        }
        return "SELECT COUNT(*) FROM (" + baseSql + ") _cnt";
    }

    /**
     * 结构校验：形状(引号/括号/注释闭合) + 首关键词只读白名单 + 一条语句。
     *
     * <p>判定一律在"骨架"上做，两个方向都要防：注释里的括号/关键字不能误判成违规，
     * 藏在第二条语句或 EXEC('...') 字符串里的 DROP 不能漏判。旧实现只看原始串的首关键词，
     * 既把 `-- 说明\nSELECT ...` 判成"格式不正确"（现网 1 个模板就是这个开头），
     * 又拦不住 `SELECT 1; DROP TABLE x`。</p>
     */
    private String validateSql(String sql)
    {
        if (sql == null || sql.trim().isEmpty())
        {
            return "SQL语句不能为空";
        }
        Shape shape = scanShape(sql);
        if (shape.error != null)
        {
            return shape.error;
        }
        String keyword = firstKeyword(shape.skeleton);
        if (keyword == null)
        {
            return "SQL语句格式不正确";
        }
        if (!READ_ONLY_KEYWORDS.contains(keyword))
        {
            return "不支持的SQL语句类型: " + keyword + "（这里只做取数，写库请走数据同步调度）";
        }
        if (stripTrailingSemicolon(shape.skeleton).indexOf(';') >= 0)
        {
            return "一次只能执行一条语句（语句中间出现了分号）；多语句脚本请拆开逐条执行";
        }
        return null;
    }

    /**
     * 只读护栏：只放行「一条 SELECT/WITH 查询」。
     *
     * <p>为什么把 EXEC/存储过程整个禁掉：过程体活在数据库里，静态层面无法判断它写不写数据，
     * `EXEC('DELETE FROM ...')` 首关键词就是 EXEC，旧护栏直接放行 —— 而这个入口是 SQL 开发和
     * 视图测试唯一暴露给前端的口子（两个 controller 都强制 readOnly=true）。
     * SELECT ... INTO 在 SQL Server 是建表、在 MySQL 配 OUTFILE 是写文件，一并禁；
     * `INTO @var` 这种取值写法保留。</p>
     */
    private String readOnlyViolation(String sql)
    {
        Shape shape = scanShape(sql);
        if (shape.error != null)
        {
            return shape.error;
        }
        String keyword = firstKeyword(shape.skeleton);
        if (keyword == null || !READ_ONLY_KEYWORDS.contains(keyword))
        {
            return "该入口仅允许只读查询(SELECT/WITH)，当前语句是 " + keyword
                    + "；EXEC/存储过程可能写数据，无法静态判定，需要落库请走数据同步调度";
        }
        Matcher m = READONLY_FORBIDDEN.matcher(shape.skeleton);
        if (m.find())
        {
            return "只读查询包含禁用构造: " + m.group() + "（禁止写表/建表/导出文件与探针函数）";
        }
        return null;
    }

    /** 骨架：注释整体删除、字符串与 [标识符] 抹成占位符，只留语法 token */
    private static final class Shape
    {
        private String skeleton = "";
        private String error;
    }

    private Shape scanShape(String sql)
    {
        Shape out = new Shape();
        StringBuilder sb = new StringBuilder(sql.length());
        int paren = 0;
        int n = sql.length();
        int i = 0;
        while (i < n)
        {
            char c = sql.charAt(i);
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-')
            {
                i = lineEnd(sql, i);
                sb.append(' ');
                continue;
            }
            // # 只在后面是空白时算注释：MySQL 认它，SQL Server 的 #temp 表名不认
            if (c == '#' && i + 1 < n && (sql.charAt(i + 1) == '#' || Character.isWhitespace(sql.charAt(i + 1))))
            {
                i = lineEnd(sql, i);
                sb.append(' ');
                continue;
            }
            if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*')
            {
                int end = sql.indexOf("*/", i + 2);
                if (end < 0)
                {
                    out.error = "SQL语法错误: 未闭合的块注释";
                    return out;
                }
                i = end + 2;
                sb.append(' ');
                continue;
            }
            if (c == '\'' || c == '"' || c == '`')
            {
                int end = closeQuote(sql, i, c);
                if (end < 0)
                {
                    out.error = "SQL语法错误: 未闭合的字符串引号";
                    return out;
                }
                sb.append(c).append(c);
                i = end;
                continue;
            }
            if (c == '[')
            {
                int end = sql.indexOf(']', i + 1);
                if (end < 0)
                {
                    out.error = "SQL语法错误: 未闭合的 [标识符]";
                    return out;
                }
                sb.append("[]");
                i = end + 1;
                continue;
            }
            if (c == '(')
            {
                paren++;
            }
            else if (c == ')')
            {
                paren--;
                if (paren < 0)
                {
                    out.error = "SQL语法错误: 多余的右括号";
                    return out;
                }
            }
            sb.append(c);
            i++;
        }
        if (paren != 0)
        {
            out.error = "SQL语法错误: 括号不匹配（缺少右括号）";
            return out;
        }
        out.skeleton = sb.toString().trim();
        return out;
    }

    /** 返回引号后的下一个下标；支持 '' 转义，同时把反斜杠当转义（MySQL 语义，猜错只会多报一次语法错） */
    private int closeQuote(String sql, int start, char quote)
    {
        int i = start + 1;
        while (i < sql.length())
        {
            char c = sql.charAt(i);
            if (c == '\\' && quote != '`' && i + 1 < sql.length())
            {
                i += 2;
                continue;
            }
            if (c == quote)
            {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == quote)
                {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        return -1;
    }

    private int lineEnd(String sql, int from)
    {
        int idx = sql.indexOf('\n', from);
        return idx < 0 ? sql.length() : idx;
    }

    /** 首关键词（大写）；骨架已去注释，所以 -- 开头 / 中文注释开头的 SQL 也能正确取到 */
    private String firstKeyword(String skeleton)
    {
        Matcher m = SQL_KEYWORD_PATTERN.matcher(skeleton == null ? "" : skeleton.trim());
        return m.find() ? m.group(1).toUpperCase() : null;
    }

    /**
     * 清洗写入目标表名，防止拼接注入：仅允许字母/数字/下划线/点(schema.table)，
     * 拒绝空格、分号、引号、括号等一切其他字符。用于 executeInsert/Update/Upsert 的表名拼接前校验。
     */
    private String sanitizeTableName(String tableName)
    {
        if (tableName == null || tableName.trim().isEmpty())
        {
            throw new ServiceException("非法的目标表名");
        }
        String v = tableName.trim();
        if (!v.matches("[A-Za-z0-9_.]+"))
        {
            throw new ServiceException("非法的目标表名: " + v);
        }
        return v;
    }

    /**
     * 清洗用于 SQL Server [标识符] 的库名，防止拼接注入：
     * 拒 brackets/分号/单引号等非安全字符，仅允许常规可打印字符。
     */
    private String sanitizeIdentifier(String name)
    {
        if (name == null || name.trim().isEmpty())
        {
            throw new ServiceException("非法的数据库名");
        }
        String v = name.trim();
        if (v.indexOf(']') >= 0 || v.indexOf('[') >= 0 || v.indexOf(';') >= 0
                || v.indexOf('\'') >= 0 || v.indexOf('"') >= 0 || !v.matches("[\\x20-\\x7E]+"))
        {
            throw new ServiceException("非法的数据库名: " + v);
        }
        return v;
    }

    /** 打开到指定 code 数据源的连接（按 dat_source 配置，不再依赖 Druid 键） */
    private Connection openConnection(String sourceCode)
    {
        SourceInfo si = loadSource(sourceCode);
        String url = (si.jdbcUrl != null && !si.jdbcUrl.isEmpty()) ? si.jdbcUrl : buildJdbcUrl(si);
        try
        {
            loadDriver(si.dbType);
            return DriverManager.getConnection(url, si.userName, si.password);
        }
        catch (SQLException e)
        {
            throw new ServiceException("连接数据源失败[" + sourceCode + "]: " + JdbcErrorMessages.connectionMessage(e));
        }
    }

    /** 用已解析的 SourceInfo 建连（同一轮同步复用元数据，避免重复读 dat_source） */
    private Connection openConnection(SourceInfo si)
    {
        String url = (si.jdbcUrl != null && !si.jdbcUrl.isEmpty()) ? si.jdbcUrl : buildJdbcUrl(si);
        try
        {
            loadDriver(si.dbType);
            return DriverManager.getConnection(url, si.userName, si.password);
        }
        catch (SQLException e)
        {
            throw new ServiceException("连接数据源失败[" + si.code + "]: " + JdbcErrorMessages.connectionMessage(e));
        }
    }

    /** 按 code 从 dat_source 读取连接配置（dat_source 位于主库） */
    private SourceInfo loadSource(String sourceCode)
    {
        if (sourceCode == null || sourceCode.isEmpty())
        {
            throw new ServiceException("数据源编码不能为空");
        }
        String ck = metaKey("src", sourceCode.toLowerCase());
        CachedMeta hit = metaGet(ck);
        if (hit != null)
        {
            return (SourceInfo) hit.value;
        }
        DataSource master;
        try
        {
            master = SpringUtils.getBean(MASTER_DS_BEAN);
        }
        catch (Exception e)
        {
            throw new ServiceException("主数据源不可用，无法解析 dispatch_source");
        }
        // status 也判：这句原先只过逻辑删除标志，而下面的报错文案写的是「不存在或未启用」——
        // 判定条件与文案不一致，结果停用的源仍能被已有调度继续取数。补齐后「停用」才是真停用。
        String sql = "SELECT code, name, db_type, host, port, user_name, password, jdbc_url, db_link_name "
                   + "FROM dispatch_source WHERE code = ? AND is_deleted = '0' AND status = '1' LIMIT 1";
        try (Connection c = master.getConnection())
        {
            SourceInfo si = querySource(c, sql, sourceCode);
            if (si != null)
            {
                metaPut(ck, si);
                return si;
            }
            String alias = LEGACY_ALIAS.get(sourceCode);
            if (alias != null)
            {
                si = querySource(c, sql, alias);
                if (si != null)
                {
                    metaPut(ck, si);
                    return si;
                }
            }
        }
        catch (SQLException e)
        {
            log.error("读取数据源配置失败: sourceCode={}", sourceCode, e);
            throw new ServiceException("读取数据源配置失败，请稍后重试或联系管理员");
        }
        throw new ServiceException("数据源不存在或未启用: " + sourceCode);
    }

    private SourceInfo querySource(Connection c, String sql, String code) throws SQLException
    {
        try (PreparedStatement ps = c.prepareStatement(sql))
        {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery())
            {
                if (rs.next())
                {
                    SourceInfo si = new SourceInfo();
                    si.code = rs.getString("code");
                    si.name = rs.getString("name");
                    si.dbType = rs.getString("db_type");
                    si.host = rs.getString("host");
                    int p = rs.getInt("port");
                    si.port = rs.wasNull() ? null : p;
                    si.userName = rs.getString("user_name");
                    // 密码列已改 AES-256-GCM 密文：解析时即还原，缓存(SourceInfo)里不落库值
                    si.password = credentialCipher.decryptCompat(rs.getString("password"));
                    si.jdbcUrl = rs.getString("jdbc_url");
                    si.dbLinkName = rs.getString("db_link_name");
                    return si;
                }
            }
        }
        return null;
    }

    private String buildJdbcUrl(SourceInfo si)
    {
        String type = si.dbType == null ? "" : si.dbType.toUpperCase();
        switch (type)
        {
            case "MYSQL":
                // rewriteBatchedStatements=true：把 addBatch 的 INSERT/UPDATE 合并成一条多值语句发送，
                // 是批量写入能否真正提速的开关(默认关闭时驱动仍逐条发)；
                // cachePrepStmts 复用语句解析，配合本轮"同一 SQL 成批提交"进一步降低往返开销。
                // connectTimeout：不配时源库失联要等操作系统级的 TCP 超时(分钟级)才报错，
                // 调度线程会被占住；只约束建连，不约束传输(全量搬运本就慢)。
                // 时区(Q039)：统一为「会话 +08:00」口径，对齐主库数据源的 connectionTimeZone+
                // forceConnectionTimeZoneToSession；这里用数字偏移 +08:00(URL 编码 %2B08:00)而不是
                // 地理名 Asia/Shanghai，因为源库可能是第三方实例、其 time_zone 系统表未必灌过 tz 数据，
                // 地理名在 force 模式下会直接建连失败；偏移形式无此依赖，也让源端 NOW()/会话时间戳可读。
                return "jdbc:mysql://" + si.host + ":" + si.port
                        + "?useUnicode=true&characterEncoding=utf8&useSSL=false"
                        + "&connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true"
                        + "&connectTimeout=10000"
                        + "&rewriteBatchedStatements=true&cachePrepStmts=true&prepStmtCacheSize=250&prepStmtCacheSqlLimit=2048";
            case "SQLSERVER":
                // loginTimeout 单位是秒(mssql-jdbc)：ERP 在广域网另一侧，端口不通时必须 10 秒内失败，
                // 否则一次试跑就挂死一个线程。传输阶段不设超时，长查询照常跑完。
                return "jdbc:sqlserver://" + si.host + ":" + si.port
                        + ";encrypt=false;trustServerCertificate=true;loginTimeout=10";
            case "ORACLE":
                return "jdbc:oracle:thin:@" + si.host + ":" + si.port;
            case "POSTGRESQL":
                return "jdbc:postgresql://" + si.host + ":" + si.port + "?connectTimeout=10";
            case "DAMENG":
                return "jdbc:dm://" + si.host + ":" + si.port;
            default:
                throw new ServiceException("不支持的数据库类型: " + si.dbType);
        }
    }

    private void loadDriver(String dbType)
    {
        try
        {
            String type = dbType == null ? "" : dbType.toUpperCase();
            switch (type)
            {
                case "MYSQL":
                    Class.forName("com.mysql.cj.jdbc.Driver");
                    break;
                case "SQLSERVER":
                    Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
                    break;
                case "ORACLE":
                    Class.forName("oracle.jdbc.OracleDriver");
                    break;
                case "POSTGRESQL":
                    Class.forName("org.postgresql.Driver");
                    break;
                case "DAMENG":
                    Class.forName("dm.jdbc.driver.DmDriver");
                    break;
            }
        }
        catch (ClassNotFoundException e)
        {
            throw new ServiceException("数据库驱动加载失败: " + dbType);
        }
    }

    /** 取数据源类型（小写，兼容既有分支判断） */
    private String getDbType(String sourceCode)
    {
        return dbTypeOf(loadSource(sourceCode));
    }

    /** 从已解析的连接信息取类型，避免二次读 dat_source */
    private String dbTypeOf(SourceInfo si)
    {
        return si.dbType == null ? "mysql" : si.dbType.toLowerCase();
    }

    // ==================== 元数据缓存(受 di.cache.enabled / di.cache.ttl 控制) ====================

    private String metaKey(String kind, String... parts)
    {
        StringBuilder sb = new StringBuilder(kind);
        for (String p : parts) sb.append('|').append(p == null ? "" : p.toLowerCase());
        return sb.toString();
    }

    private CachedMeta metaGet(String key)
    {
        if (!cfg().cacheEnabled()) return null;
        CachedMeta m = metaCache.get(key);
        if (m == null) return null;
        if (m.expireAt < System.currentTimeMillis())
        {
            metaCache.remove(key, m);
            return null;
        }
        return m;
    }

    private void metaPut(String key, Object value)
    {
        if (!cfg().cacheEnabled() || value == null) return;
        metaCache.put(key, new CachedMeta(value, System.currentTimeMillis() + cfg().cacheTtlMs()));
    }

    private DispatchSyncSettings cfg()
    {
        return settings != null ? settings : DEFAULT_SETTINGS;
    }

    @Override
    public void clearMetadataCache()
    {
        int n = metaCache.size();
        metaCache.clear();
        log.info("[DI] 元数据缓存已清空(共 {} 项)", n);
    }

    /** 缓存的元数据条目 */
    private static final class CachedMeta
    {
        final Object value;
        final long expireAt;
        CachedMeta(Object value, long expireAt) { this.value = value; this.expireAt = expireAt; }
    }

    /** 数据源连接信息（来自 dat_source） */
    private static class SourceInfo
    {
        String code;
        String name;
        String dbType;
        String host;
        Integer port;
        String userName;
        String password;
        String jdbcUrl;
        String dbLinkName;
    }
}
