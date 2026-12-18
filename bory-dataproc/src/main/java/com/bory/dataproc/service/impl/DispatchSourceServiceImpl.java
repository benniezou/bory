package com.bory.dataproc.service.impl;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.dataproc.config.JdbcGuardProperties;
import com.bory.dataproc.domain.DispatchSource;
import com.bory.dataproc.domain.DispatchSourceColumn;
import com.bory.dataproc.domain.DispatchSourceTable;
import com.bory.dataproc.mapper.DispatchSourceColumnMapper;
import com.bory.dataproc.mapper.DispatchSourceMapper;
import com.bory.dataproc.mapper.DispatchSourceTableMapper;
import com.bory.dataproc.service.IDispatchSourceService;
import com.bory.dataproc.support.JdbcErrorMessages;
import com.bory.dataproc.support.JdbcUrlGuard;
import com.bory.system.helper.UserInfoHelper;
import com.bory.system.service.IBusinessCodeService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.security.CredentialCipher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 数据源管理 Service实现
 *
 * 本类抛出的异常全部走 ServiceException：数据源的排障文案（连不上、库名非法、驱动缺失）
 * 是给配置人员看的，必须原样回显；而 GlobalExceptionHandler 对 RuntimeException 只返回固定文案。
 *
 * @author bory
 */
@Service
public class DispatchSourceServiceImpl implements IDispatchSourceService
{
    /** 编码规则标识：数据源编码（sys_code_rule.rule_code，前缀与位数见规则行） */
    private static final String CODE_RULE_DATA_SOURCE = "DATA_SOURCE";

    // 在类中添加 Logger:
    private static final Logger log = LoggerFactory.getLogger(DispatchSourceServiceImpl.class);

    @Autowired
    private DispatchSourceMapper sysSourceMapper;
    @Autowired
    private DispatchSourceTableMapper sysSourceTableMapper;
    @Autowired
    private DispatchSourceColumnMapper sysSourceColumnMapper;
    @Autowired
    private UserInfoHelper userInfoHelper;
    /** 数据源编码由编码中心按规则发号，不再读前端传入的码 */
    @Autowired
    private IBusinessCodeService businessCodeService;
    /** 密码列 AES-256-GCM 加解密（Q032/BORY-12-0074）：写路径加密，取用处兼容存量明文 */
    @Autowired
    private CredentialCipher credentialCipher;
    /** JDBC 连接护栏（Q114/BORY-12-0329）：scheme/host 白名单 + 危险参数黑名单 */
    @Autowired
    private JdbcUrlGuard jdbcUrlGuard;
    /** 护栏阈值配置（含 testConnection 每用户每分钟限流次数） */
    @Autowired
    private JdbcGuardProperties jdbcGuardProperties;

    /** testConnection 限流窗口：用户 -> [分钟数, 该分钟累计次数]（Q114） */
    private final ConcurrentMap<String, long[]> testRateWindows = new ConcurrentHashMap<>();

    @Override
    public DispatchSource selectDispatchSourceById(Long id)
    {
        return sysSourceMapper.selectById(id);
    }

    @Override
    public List<DispatchSource> selectDispatchSourceList(DispatchSource sysSource)
    {
        List<DispatchSource> list = sysSourceMapper.selectList(new LambdaQueryWrapper<DispatchSource>()
                .like(StringUtils.isNotEmpty(sysSource.getCode()), DispatchSource::getCode, sysSource.getCode())
                .like(StringUtils.isNotEmpty(sysSource.getName()), DispatchSource::getName, sysSource.getName())
                .eq(StringUtils.isNotEmpty(sysSource.getSourceCategory()), DispatchSource::getSourceCategory, sysSource.getSourceCategory())
                .eq(StringUtils.isNotEmpty(sysSource.getDbType()), DispatchSource::getDbType, sysSource.getDbType())
                .eq(StringUtils.isNotEmpty(sysSource.getStatus()), DispatchSource::getStatus, sysSource.getStatus())
                .orderByAsc(DispatchSource::getSourceCategory)
                .orderByAsc(DispatchSource::getCode));
        userInfoHelper.resolve(list);
        return list;
    }

    @Override
    public int insertDispatchSource(DispatchSource sysSource)
    {
        // 数据源编码归编码中心管：这一条配的是服务端发号，前端带上来的码一律不作数。
        // 取号跑在编码中心自己的 REQUIRES_NEW 事务里，本单保存失败会留下空号，这是既定契约（§6.6）
        sysSource.setCode(businessCodeService.generate(CODE_RULE_DATA_SOURCE));
        checkSourceCodeUnique(sysSource);
        checkJdbcUrlSafe(sysSource);
        // 密码 AES-256-GCM 密文落库（ENC: 前缀），库表不再存明文
        sysSource.setPassword(credentialCipher.encrypt(sysSource.getPassword()));
        return sysSourceMapper.insert(sysSource);
    }

    @Override
    public int updateDispatchSource(DispatchSource sysSource)
    {
        // 数据源编码是规则 dat_source.code 管的号面：编辑不许改号，置 null 让 MyBatis-Plus 不更新这一列
        sysSource.setCode(null);
        checkJdbcUrlSafe(sysSource);
        // 密码为空(界面不回显)时不覆盖原密码：置 null 让 MyBatis-Plus NOT_NULL 策略忽略该列
        if (StringUtils.isEmpty(sysSource.getPassword()))
        {
            sysSource.setPassword(null);
        }
        else
        {
            // 提交了新密码：加密后落库（encrypt 对已带 ENC: 前缀的值幂等，不会二次加密）
            sysSource.setPassword(credentialCipher.encrypt(sysSource.getPassword()));
        }
        return sysSourceMapper.updateById(sysSource);
    }

    /** 校验数据源编码(source_code)业务主键唯一 */
    private void checkSourceCodeUnique(DispatchSource sysSource)
    {
        if (StringUtils.isEmpty(sysSource.getCode()))
        {
            return;
        }
        Long count = sysSourceMapper.selectCount(new LambdaQueryWrapper<DispatchSource>()
                .eq(DispatchSource::getCode, sysSource.getCode())
                .ne(sysSource.getId() != null, DispatchSource::getId, sysSource.getId()));
        if (count != null && count > 0)
        {
            throw new ServiceException("数据源编码已存在：" + sysSource.getCode());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDispatchSourceByIds(Long[] ids)
    {
        List<Long> idList = List.of(ids);
        // 查询关联的表记录
        List<DispatchSourceTable> tables = sysSourceTableMapper.selectList(
                new LambdaQueryWrapper<DispatchSourceTable>().in(DispatchSourceTable::getSourceId, idList));
        if (!tables.isEmpty())
        {
            List<Long> tableIds = tables.stream().map(DispatchSourceTable::getId).toList();
            // 删除关联的列映射
            sysSourceColumnMapper.delete(
                    new LambdaQueryWrapper<DispatchSourceColumn>().in(DispatchSourceColumn::getTableId, tableIds));
            // 删除关联的表记录
            sysSourceTableMapper.deleteByIds(tableIds);
        }
        // 删除数据源
        return sysSourceMapper.deleteByIds(List.of(ids));
    }

    @Override
    public List<String> selectRemoteDatabases(Long sourceId)
    {
        DispatchSource source = requireSource(sourceId);
        String dbType = normalizeType(source.getDbType());
        List<String> databases = new ArrayList<>();
        try (Connection conn = openRemote(source))
        {
            if ("MYSQL".equals(dbType))
            {
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SHOW DATABASES"))
                {
                    while (rs.next()) databases.add(rs.getString(1));
                }
            }
            else if ("SQLSERVER".equals(dbType))
            {
                databases.addAll(listSqlServerDatabases(conn));
            }
            else
            {
                DatabaseMetaData metaData = conn.getMetaData();
                try (ResultSet rs = metaData.getCatalogs())
                {
                    while (rs.next()) databases.add(rs.getString(1));
                }
                if (databases.isEmpty())
                {
                    try (ResultSet rs = metaData.getSchemas())
                    {
                        while (rs.next()) databases.add(rs.getString(1));
                    }
                }
            }
        }
        catch (Exception e)
        {
            log.error("查询远程数据库列表失败: sourceId={}", sourceId, e);
            throw new ServiceException("查询数据库列表失败，请检查数据源连接或稍后重试");
        }
        return databases;
    }

    @Override
    public List<Map<String, String>> selectRemoteTables(Long sourceId, String database)
    {
        DispatchSource source = requireSource(sourceId);
        String dbType = normalizeType(source.getDbType());
        List<Map<String, String>> tables = new ArrayList<>();
        try (Connection conn = openRemote(source))
        {
            if ("MYSQL".equals(dbType))
            {
                // 指定库则过滤该库，否则枚举全部非系统库
                String sql = "SELECT TABLE_NAME, TABLE_TYPE, TABLE_COMMENT FROM information_schema.tables "
                        + "WHERE table_schema NOT IN ('information_schema','mysql','performance_schema','sys')"
                        + (StringUtils.isNotEmpty(database) ? " AND table_schema = ?" : "")
                        + " ORDER BY TABLE_NAME";
                try (PreparedStatement ps = conn.prepareStatement(sql))
                {
                    if (StringUtils.isNotEmpty(database)) ps.setString(1, database);
                    try (ResultSet rs = ps.executeQuery())
                    {
                        while (rs.next())
                        {
                            Map<String, String> t = new LinkedHashMap<>();
                            t.put("tableName", rs.getString("TABLE_NAME"));
                            t.put("tableType", rs.getString("TABLE_TYPE"));
                            t.put("remarks", rs.getString("TABLE_COMMENT"));
                            tables.add(t);
                        }
                    }
                }
            }
            else if ("SQLSERVER".equals(dbType))
            {
                // SQL Server 连接默认落在 master，必须按目标库跨库查询，否则拉不到表
                List<String> targets = StringUtils.isNotEmpty(database)
                        ? Arrays.asList(database) : listSqlServerDatabases(conn);
                for (String db : targets)
                {
                    String safe = sanitizeIdentifier(db);
                    String sql = "SELECT TABLE_NAME, TABLE_TYPE FROM [" + safe + "].INFORMATION_SCHEMA.TABLES "
                            + "WHERE TABLE_TYPE = 'BASE TABLE' ORDER BY TABLE_NAME";
                    try (Statement st = conn.createStatement();
                         ResultSet rs = st.executeQuery(sql))
                    {
                        while (rs.next())
                        {
                            Map<String, String> t = new LinkedHashMap<>();
                            t.put("tableName", rs.getString("TABLE_NAME"));
                            t.put("tableType", rs.getString("TABLE_TYPE"));
                            t.put("remarks", null);
                            tables.add(t);
                        }
                    }
                }
            }
            else
            {
                DatabaseMetaData metaData = conn.getMetaData();
                String catalog = StringUtils.isNotEmpty(database) ? database : conn.getCatalog();
                try (ResultSet rs = metaData.getTables(catalog, null, "%", new String[] { "TABLE", "VIEW" }))
                {
                    while (rs.next())
                    {
                        Map<String, String> t = new LinkedHashMap<>();
                        t.put("tableName", rs.getString("TABLE_NAME"));
                        t.put("tableType", rs.getString("TABLE_TYPE"));
                        t.put("remarks", rs.getString("REMARKS"));
                        tables.add(t);
                    }
                }
            }
        }
        catch (Exception e)
        {
            log.error("查询远程表列表失败: sourceId={}, database={}", sourceId, database, e);
            throw new ServiceException("查询远程表失败，请检查数据源连接或稍后重试");
        }
        return tables;
    }

    @Override
    public List<Map<String, Object>> selectRemoteTableColumns(Long sourceId, String database, String tableName)
    {
        DispatchSource source = requireSource(sourceId);
        String dbType = normalizeType(source.getDbType());
        List<Map<String, Object>> columns = new ArrayList<>();
        try (Connection conn = openRemote(source))
        {
            if ("MYSQL".equals(dbType))
            {
                String sql = "SELECT COLUMN_NAME, DATA_TYPE, COLUMN_COMMENT, IS_NULLABLE, COLUMN_KEY, ORDINAL_POSITION "
                        + "FROM information_schema.columns WHERE table_name = ?"
                        + (StringUtils.isNotEmpty(database) ? " AND table_schema = ?" : "")
                        + " ORDER BY ORDINAL_POSITION";
                try (PreparedStatement ps = conn.prepareStatement(sql))
                {
                    ps.setString(1, tableName);
                    if (StringUtils.isNotEmpty(database)) ps.setString(2, database);
                    try (ResultSet rs = ps.executeQuery())
                    {
                        while (rs.next())
                        {
                            Map<String, Object> col = new LinkedHashMap<>();
                            col.put("columnName", rs.getString("COLUMN_NAME"));
                            col.put("typeName", rs.getString("DATA_TYPE"));
                            col.put("remarks", rs.getString("COLUMN_COMMENT"));
                            col.put("nullable", "YES".equalsIgnoreCase(rs.getString("IS_NULLABLE")));
                            col.put("isPk", "PRI".equals(rs.getString("COLUMN_KEY")));
                            col.put("ordinalPosition", rs.getInt("ORDINAL_POSITION"));
                            columns.add(col);
                        }
                    }
                }
            }
            else if ("SQLSERVER".equals(dbType))
            {
                String db = StringUtils.isNotEmpty(database) ? database : conn.getCatalog();
                String safe = sanitizeIdentifier(db);
                Set<String> pkColumns = new HashSet<>();
                String pkSql = "SELECT KU.COLUMN_NAME FROM [" + safe + "].INFORMATION_SCHEMA.TABLE_CONSTRAINTS TC "
                        + "JOIN [" + safe + "].INFORMATION_SCHEMA.KEY_COLUMN_USAGE KU "
                        + "ON TC.CONSTRAINT_NAME = KU.CONSTRAINT_NAME AND TC.CONSTRAINT_SCHEMA = KU.CONSTRAINT_SCHEMA "
                        + "WHERE TC.CONSTRAINT_TYPE = 'PRIMARY KEY' AND KU.TABLE_NAME = ?";
                try (PreparedStatement ps = conn.prepareStatement(pkSql))
                {
                    ps.setString(1, tableName);
                    try (ResultSet rs = ps.executeQuery())
                    {
                        while (rs.next()) pkColumns.add(rs.getString(1));
                    }
                }
                String colSql = "SELECT COLUMN_NAME, DATA_TYPE, IS_NULLABLE, ORDINAL_POSITION "
                        + "FROM [" + safe + "].INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ? ORDER BY ORDINAL_POSITION";
                try (PreparedStatement ps = conn.prepareStatement(colSql))
                {
                    ps.setString(1, tableName);
                    try (ResultSet rs = ps.executeQuery())
                    {
                        while (rs.next())
                        {
                            Map<String, Object> col = new LinkedHashMap<>();
                            String colName = rs.getString("COLUMN_NAME");
                            col.put("columnName", colName);
                            col.put("typeName", rs.getString("DATA_TYPE"));
                            col.put("nullable", "YES".equalsIgnoreCase(rs.getString("IS_NULLABLE")));
                            col.put("isPk", pkColumns.contains(colName));
                            col.put("ordinalPosition", rs.getInt("ORDINAL_POSITION"));
                            columns.add(col);
                        }
                    }
                }
            }
            else
            {
                DatabaseMetaData metaData = conn.getMetaData();
                String catalog = StringUtils.isNotEmpty(database) ? database : conn.getCatalog();
                List<String> pkColumns = new ArrayList<>();
                try (ResultSet pkRs = metaData.getPrimaryKeys(catalog, null, tableName))
                {
                    while (pkRs.next()) pkColumns.add(pkRs.getString("COLUMN_NAME"));
                }
                try (ResultSet rs = metaData.getColumns(catalog, null, tableName, "%"))
                {
                    while (rs.next())
                    {
                        Map<String, Object> col = new LinkedHashMap<>();
                        String colName = rs.getString("COLUMN_NAME");
                        col.put("columnName", colName);
                        col.put("typeName", rs.getString("TYPE_NAME"));
                        col.put("columnSize", rs.getInt("COLUMN_SIZE"));
                        col.put("decimalDigits", rs.getInt("DECIMAL_DIGITS"));
                        col.put("nullable", "YES".equals(rs.getString("IS_NULLABLE")));
                        col.put("remarks", rs.getString("REMARKS"));
                        col.put("isPk", pkColumns.contains(colName));
                        col.put("ordinalPosition", rs.getInt("ORDINAL_POSITION"));
                        columns.add(col);
                    }
                }
            }
        }
        catch (Exception e)
        {
            log.error("查询远程表列信息失败: sourceId={}, database={}, tableName={}", sourceId, database, tableName, e);
            throw new ServiceException("查询远程列信息失败，请检查目标表配置或稍后重试");
        }
        return columns;
    }

    /** 取数据源，不存在则抛错 */
    private DispatchSource requireSource(Long sourceId)
    {
        DispatchSource source = sysSourceMapper.selectById(sourceId);
        if (source == null)
        {
            throw new ServiceException("数据源不存在");
        }
        return source;
    }

    /** 依据数据源配置打开远程连接 */
    private Connection openRemote(DispatchSource source)
    {
        loadDriver(normalizeType(source.getDbType()));
        try
        {
            // 库里存的是密文：建连前还原明文（存量未迁移行无前缀，原样透传）
            return DriverManager.getConnection(buildJdbcUrl(source), source.getUserName(),
                    credentialCipher.decryptCompat(source.getPassword()));
        }
        catch (SQLException e)
        {
            throw new ServiceException("连接数据源失败: " + JdbcErrorMessages.connectionMessage(e));
        }
    }

    /** SQL Server: 列出可登记的库(排除系统库) */
    private List<String> listSqlServerDatabases(Connection conn) throws SQLException
    {
        List<String> dbs = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT name FROM sys.databases WHERE name NOT IN ('master','tempdb','model','msdb') ORDER BY name"))
        {
            while (rs.next()) dbs.add(rs.getString(1));
        }
        return dbs;
    }

    /** 归一化数据库类型为大写关键字 */
    private String normalizeType(String dbType)
    {
        return dbType == null ? "" : dbType.trim().toUpperCase();
    }

    /** 校验 SQL Server 标识符(库名)，防注入：仅允许可打印 ASCII 且排除 ] ; ' 等危险字符 */
    private String sanitizeIdentifier(String name)
    {
        if (name == null || name.trim().isEmpty())
        {
            throw new ServiceException("非法的数据库名");
        }
        String v = name.trim();
        if (v.indexOf(']') >= 0 || v.indexOf(';') >= 0 || v.indexOf('\'') >= 0 || !v.matches("[\\x20-\\x7E]+"))
        {
            throw new ServiceException("非法的数据库名: " + v);
        }
        return v;
    }

    /**
     * 根据数据源信息构建JDBC连接URL（不再拼接数据库名，连接后通过SQL切换）。
     *
     * <p>Q114/BORY-12-0329：外部可控的两条入路（登记的 jdbcUrl、host/port 拼接）都先过
     * {@link JdbcUrlGuard}（scheme/host 白名单 + 危险参数黑名单），校验不过直接抛
     * ServiceException 拒建连——恶意 URL 不允许到达 DriverManager.getConnection。</p>
     */
    private String buildJdbcUrl(DispatchSource source)
    {
        if (source.getJdbcUrl() != null && !source.getJdbcUrl().isEmpty())
        {
            jdbcUrlGuard.assertUrlAllowed(source.getJdbcUrl(), source.getDbType());
            return source.getJdbcUrl();
        }
        String host = source.getHost();
        Integer port = source.getPort();
        jdbcUrlGuard.assertHostPortAllowed(source.getDbType(), host, port);
        switch (source.getDbType())
        {
            case "MYSQL":
                // 时区(Q039)：弃用 serverTimezone 旧别名，统一 connectionTimeZone+强制会话 +08:00，
                // 与主库(application-druid.yml)和数仓搬运链路同口径；用数字偏移避免源库 tz 表缺失问题。
                // Q114：useSSL=false 改 true——Connector/J 将 useSSL=true 且未设 verifyServerCertificate
                // 映射为 sslMode=REQUIRED（仅加密、不校验证书），内网无服务端证书的老库照常可连，
                // 异常口径见 JdbcErrorMessages：服务端只剩 TLS1.0/1.1 时报协议版本错误而非明文降级。
                return "jdbc:mysql://" + host + ":" + port
                        + "?useUnicode=true&characterEncoding=utf8&useSSL=true"
                        + "&connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true";
            case "SQLSERVER":
                // Q114 保留现状（双读口径，BORY-12-0074/Q032 同源纪律）：现网 MSSQL 无受信证书，
                // 且存量服务端可能仅有 TLS1.0/1.1（mssql-jdbc 13.x 要求 TLS1.2+，见 JdbcErrorMessages），
                // 翻 encrypt=true 会直接掐断既有集成；待服务端证书改造后由部署侧收紧。
                return "jdbc:sqlserver://" + host + ":" + port + ";encrypt=false;trustServerCertificate=true";
            case "ORACLE":
                return "jdbc:oracle:thin:@" + host + ":" + port;
            case "POSTGRESQL":
                return "jdbc:postgresql://" + host + ":" + port;
            case "DAMENG":
                return "jdbc:dm://" + host + ":" + port;
            default:
                throw new ServiceException("不支持的数据库类型: " + source.getDbType());
        }
    }

    /** 保存路径护栏（Q114）：登记的 jdbcUrl 非空即校验，恶意 URL 不落库、不进调度 */
    private void checkJdbcUrlSafe(DispatchSource source)
    {
        if (source != null && StringUtils.isNotEmpty(source.getJdbcUrl()))
        {
            jdbcUrlGuard.assertUrlAllowed(source.getJdbcUrl(), source.getDbType());
        }
    }

    /** 当前操作人（审计/限流键）；非 Web 线程无安全上下文时回落 anonymous */
    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception ignore)
        {
            log.warn("获取当前登录用户失败，按 anonymous 处理", ignore);
            return "anonymous";
        }
    }

    /** testConnection 每用户每分钟固定窗口限流（Q114）：压制凭据盲试与内网探测 */
    private void checkTestConnectionRate()
    {
        int limit = jdbcGuardProperties.getTestRatePerMinute();
        long minute = System.currentTimeMillis() / 60_000L;
        String operator = currentOperator();
        long[] window = testRateWindows.compute(operator, (k, v) ->
        {
            if (v == null || v[0] != minute)
            {
                return new long[] { minute, 1 };
            }
            v[1]++;
            return v;
        });
        // 窗口切换即放行重置；越限抛错
        if (window[1] > limit)
        {
            log.warn("测试连接限流: operator={}, 本分钟第 {} 次, 上限 {}", operator, window[1], limit);
            throw new ServiceException("测试连接过于频繁，请一分钟后重试（每用户每分钟限 " + limit + " 次）");
        }
        // 简易回收：条目过多时清掉非当前分钟的窗口，防 map 无界增长
        if (testRateWindows.size() > 512)
        {
            testRateWindows.entrySet().removeIf(e -> e.getValue()[0] != minute);
        }
    }

    /** 加载数据库JDBC驱动 */
    private void loadDriver(String dbType)
    {
        try
        {
            switch (dbType)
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
            throw new ServiceException("数据库驱动加载失败: " + dbType + ", 请确保对应驱动jar已添加到classpath");
        }
    }

    @Override
    public Map<String, Object> testConnection(DispatchSource sysSource)
    {
        // Q114：该端点带 dispatch:source:test 权限且收整实体请求体，属权限内可达的攻击面；
        // 先限流（每用户每分钟），再校验（buildJdbcUrl 内过白名单/黑名单），通过后落审计留痕。
        checkTestConnectionRate();
        Map<String, Object> result = new HashMap<>();
        // 如果传入的是已有数据源ID，则先查询完整信息
        DispatchSource source = sysSource;
        if (sysSource.getId() != null && (sysSource.getHost() == null || StringUtils.isEmpty(sysSource.getPassword())))
        {
            DispatchSource exist = sysSourceMapper.selectById(sysSource.getId());
            if (exist == null)
            {
                result.put("success", false);
                result.put("message", "数据源不存在");
                return result;
            }
            // 界面不回显密码：编辑态测试连接时补齐已存密码（密文先还原，存量明文行原样透传）
            if (StringUtils.isEmpty(sysSource.getPassword()))
            {
                sysSource.setPassword(credentialCipher.decryptCompat(exist.getPassword()));
            }
            if (sysSource.getHost() == null)
            {
                source = exist;
            }
        }
        if (source.getDbType() == null || source.getDbType().isEmpty())
        {
            result.put("success", false);
            result.put("message", "请选择数据库类型");
            return result;
        }
        String operator = currentOperator();
        String jdbcUrl = buildJdbcUrl(source);
        // 审计只记 scheme://host:port，绝不记整串 jdbcUrl（内嵌 user/password 参数会随日志泄露）
        log.info("测试连接审计: operator={}, target={}", operator, safeTargetLabel(source, jdbcUrl));
        long startTime = System.currentTimeMillis();
        try
        {
            loadDriver(source.getDbType());
            // source 可能是整行回填的 exist（密码为密文），建连前统一走双读还原
            try (Connection conn = DriverManager.getConnection(jdbcUrl, source.getUserName(),
                    credentialCipher.decryptCompat(source.getPassword())))
            {
                long elapsed = System.currentTimeMillis() - startTime;
                result.put("success", true);
                result.put("message", "连接成功！耗时 " + elapsed + "ms，数据库产品: " + conn.getMetaData().getDatabaseProductName() + " " + conn.getMetaData().getDatabaseProductVersion());
            }
        }
        catch (Exception e)
        {
            log.error("测试连接失败: operator={}, target={}", operator, safeTargetLabel(source, jdbcUrl), e);
            result.put("success", false);
            result.put("message", "连接失败: " + JdbcErrorMessages.connectionMessage(e));
        }
        return result;
    }

    /** 审计用目标摘要：jdbcUrl 路径走护栏解析（已判合法），host/port 路径直接取登记值 */
    private String safeTargetLabel(DispatchSource source, String jdbcUrl)
    {
        try
        {
            if (StringUtils.isNotEmpty(source.getJdbcUrl()))
            {
                return jdbcUrlGuard.auditLabelOfUrl(jdbcUrl, source.getDbType());
            }
            String scheme = normalizeType(source.getDbType()).toLowerCase(java.util.Locale.ROOT);
            return scheme + "://" + source.getHost() + ":" + source.getPort();
        }
        catch (Exception ignore)
        {
            // 摘要生成失败不影响主流程，退化为只记类型
            log.warn("生成目标摘要失败，退化为数据库类型: dbType={}", source.getDbType(), ignore);
            return "dbType=" + source.getDbType();
        }
    }
}
