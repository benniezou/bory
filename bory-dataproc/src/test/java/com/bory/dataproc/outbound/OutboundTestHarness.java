package com.bory.dataproc.outbound;

import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.mapper.ApiOutboundAllowlistMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundAttemptMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundOutboxMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;
import com.bory.dataproc.outbound.policy.UrlSecurityValidator;

/**
 * 外呼网关闭环测试夹具：真 H2（MySQL 兼容模式）+ 真 DDL + 真 Mapper + 真 SQL。
 *
 * <p>为什么不用 Mockito 打桩 Mapper：本次要证明的就是「条件 UPDATE 抢占 / fencing 回写」在
 * 真实数据库上确实只让一个赢家通过，而 mock 只能证明「我调了某个方法」。
 * 状态机、行锁语义、CHECK 约束、唯一索引这些恰恰是 mock 永远测不出来的部分。
 *
 * <p>DDL 只有一份：{@code src/main/resources/mapper/outbound/api_outbound_gateway.sql}（生产口径），
 * 测试执行前做机械转换去掉 MySQL 专属子句。转换的正确性由
 * {@code OutboundDdlContractTest} 的逐列比对守住 —— 它同时比对原始文件与转换后脚本，
 * 所以「转换把列吃掉」不会静默通过。
 *
 * <p>每轮一个独立内存库（{@code DB_CLOSE_DELAY=-1} 靠 close 释放），用例之间不共享状态：
 * 共享库会让上一个用例残留的 PENDING 行被下一个用例的轮询捞走，断言就成了看运气。
 *
 * @author bory
 */
final class OutboundTestHarness implements AutoCloseable
{
    /** 生产 DDL 在模块资源里的位置（同时也是运维执行的那一份） */
    static final String DDL_RESOURCE = "/mapper/outbound/api_outbound_gateway.sql";

    private final String jdbcUrl;
    private final SqlSessionFactory factory;
    final ApiOutboundTaskMapper taskMapper;
    final ApiOutboundOutboxMapper outboxMapper;
    final ApiOutboundAttemptMapper attemptMapper;
    final ApiOutboundAllowlistMapper allowlistMapper;
    final OutboundProperties props;

    private OutboundTestHarness(String jdbcUrl, SqlSessionFactory factory, OutboundProperties props)
    {
        this.jdbcUrl = jdbcUrl;
        this.factory = factory;
        this.taskMapper = perCallMapper(ApiOutboundTaskMapper.class);
        this.outboxMapper = perCallMapper(ApiOutboundOutboxMapper.class);
        this.attemptMapper = perCallMapper(ApiOutboundAttemptMapper.class);
        this.allowlistMapper = perCallMapper(ApiOutboundAllowlistMapper.class);
        this.props = props;
    }

    /**
     * 每次调用开一个 autocommit 会话、用完即关。
     *
     * <p>这既是生产语义（没有事务注解的 Mapper 调用各自一条连接），也顺手排掉两类假信号：
     * 长会话的 MyBatis 本地缓存会返回上一刻的行、H2 事务快照会看见过期的时间边界，
     * 两者都会让「到期候选」「租约回收」这类断言看起来像 SQL 写错了。
     */
    @SuppressWarnings("unchecked")
    <T> T perCallMapper(Class<T> type)
    {
        return (T) java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
                (proxy, method, args) ->
                {
                    try (SqlSession s = factory.openSession(true))
                    {
                        return method.invoke(s.getMapper(type), args);
                    }
                    catch (java.lang.reflect.InvocationTargetException e)
                    {
                        throw e.getCause();
                    }
                });
    }

    /**
     * 建库并执行 DDL。
     *
     * @param name 库名（每个测试方法唯一）
     * @return 夹具，调用方负责 close
     */
    static OutboundTestHarness open(String name)
    {
        String url = "jdbc:h2:mem:" + name + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        String raw = readDdl();
        List<String> statements = splitStatements(toH2(raw));
        // 扫描范围自证：文件被清空/改名后语句数会掉到 0，这里先炸，后面的断言才不是空跑
        if (statements.size() < 10)
        {
            throw new IllegalStateException("DDL 采集范围异常：语句数=" + statements.size()
                    + "，预期至少 10（6 张表 + 索引）");
        }
        try (Connection c = DriverManager.getConnection(url, "sa", ""); Statement st = c.createStatement())
        {
            for (String sql : statements)
            {
                st.execute(sql);
            }
        }
        catch (SQLException e)
        {
            throw new IllegalStateException("DDL 执行失败: " + e.getMessage(), e);
        }

        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("outbound-test", new JdbcTransactionFactory(),
                new UnpooledDataSource("org.h2.Driver", url, "sa", "")));
        GlobalConfig gc = new GlobalConfig();
        gc.setBanner(false);
        // 不显式给 DbConfig，MybatisXMLLanguageDriver 会在拿全局配置时空指针
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        cfg.addMapper(ApiOutboundTaskMapper.class);
        cfg.addMapper(ApiOutboundOutboxMapper.class);
        cfg.addMapper(ApiOutboundAttemptMapper.class);
        cfg.addMapper(ApiOutboundAllowlistMapper.class);
        SqlSessionFactory factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
        return new OutboundTestHarness(url, factory, new OutboundProperties());
    }

    static String readDdl()
    {
        try (InputStream in = OutboundTestHarness.class.getResourceAsStream(DDL_RESOURCE))
        {
            if (in == null)
            {
                throw new IllegalStateException("找不到生产 DDL 资源: " + DDL_RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (java.io.IOException e)
        {
            throw new UncheckedIOException(e);
        }
    }

    /** 独立连接：用来证明「领取已提交」而不是「同一会话里看得见」 */
    Connection newConnection()
    {
        try
        {
            return DriverManager.getConnection(jdbcUrl, "sa", "");
        }
        catch (SQLException e)
        {
            throw new IllegalStateException(e);
        }
    }

    SqlSessionFactory sessionFactory()
    {
        return factory;
    }

    /**
     * 环回放行的地址校验器：只为本机 stub 服务而放开「解析结果不得为环回」这一条，
     * 协议/端口/长度/userinfo 等其余校验保持真实。
     *
     * <p>刻意用覆写而不是往生产配置里加「允许内网」开关：那把刀一旦进配置，
     * 现网误配就等于把 SSRF 防线整条关掉。
     */
    UrlSecurityValidator loopbackTolerantValidator()
    {
        return new UrlSecurityValidator(props.getHttp())
        {
            @Override
            public List<InetAddress> resolveAndCheck(String host)
            {
                try
                {
                    return List.of(InetAddress.getAllByName(host));
                }
                catch (UnknownHostException e)
                {
                    throw new UrlSecurityValidator.TargetRejectedException("DNS_UNRESOLVED", host);
                }
            }
        };
    }

    @Override
    public void close()
    {
        try
        {
            try (Connection c = DriverManager.getConnection(jdbcUrl, "sa", "");
                 Statement st = c.createStatement())
            {
                st.execute("SHUTDOWN");
            }
        }
        catch (SQLException e)
        {
            // 内存库释放失败不影响用例结论
        }
    }

    // ==========================================================================
    // MySQL DDL -> H2 机械转换（去掉 MySQL 专属子句，不改列定义）
    // ==========================================================================
    private static final Pattern CREATE_LIKE = Pattern.compile(
            "(?i)CREATE\\s+TABLE\\s+IF\\s+NOT\\s+EXISTS\\s+(\\w+)\\s+LIKE\\s+(\\w+)\\s*;");
    private static final Pattern DROP_HISTORY_UNIQUE = Pattern.compile(
            "(?i)ALTER\\s+TABLE\\s+api_outbound_task_history\\s+DROP\\s+INDEX\\s+uk_outb_idempotency\\s*;");

    static String toH2(String raw)
    {
        String s = raw;
        s = s.replaceAll("(?im)^\\s*--.*$", "");
        s = s.replaceAll("(?s)/\\*.*?\\*/", "");
        // H2 没有 CREATE TABLE ... LIKE；归档表只要求「列与主表一致」，CTAS 零行即等价
        s = CREATE_LIKE.matcher(s).replaceAll("CREATE TABLE $1 AS SELECT * FROM $2 WHERE 1 = 0;");
        // CTAS 不会复制主表索引（含唯一索引），H2 夹具无需也不支持该 ALTER
        s = DROP_HISTORY_UNIQUE.matcher(s).replaceAll("");
        s = s.replaceAll("(?i)\\)\\s*ENGINE\\s*=\\s*[^;]*;", ") ;");
        s = s.replaceAll("(?i)\\bCOMMENT\\s+'(?:[^']|'')*'\\s*", "");
        return s;
    }

    /** 按分号切语句，忽略字符串内的分号（DDL 注释里出现过中文分号场景） */
    static List<String> splitStatements(String sql)
    {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inString = false;
        for (int i = 0; i < sql.length(); i++)
        {
            char ch = sql.charAt(i);
            if (ch == '\'')
            {
                inString = !inString;
            }
            if (ch == ';' && !inString)
            {
                if (!cur.toString().isBlank())
                {
                    out.add(cur.toString());
                }
                cur.setLength(0);
            }
            else
            {
                cur.append(ch);
            }
        }
        if (!cur.toString().isBlank())
        {
            out.add(cur.toString());
        }
        return out;
    }
}
