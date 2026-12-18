package com.bory.dataproc.support;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.service.IDispatchSqlExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 目标库反查(LOOKUP)：把「目标库里已存在的 id」按源行的某个值查回来，供字段映射当取值用。
 *
 * <p>表达式是一段受限的只读 SELECT 模板，形状：</p>
 * <pre>
 *   SELECT id FROM material_material WHERE plant_code = {c_code} AND code = {part} AND active_flag = 1
 * </pre>
 * <p>花括号里是<b>源行列名</b>，取值时按绑定参数送进目标库，绝不拼进 SQL 文本；不带花括号的条件原样带上。
 * 花括号以外出现 {@code ?}、分号、注释、子查询一律拒绝——宁可保存不下来，也不能让配置里的一段文本
 * 变成目标库上的任意 SQL。</p>
 *
 * <p>一趟同步一个实例(缓存作用域=单批次)：首批反查时把「条件列 + 取值列」整表读进内存，之后逐行命中
 * 直接取，不再回目标库；超过 {@link #PRELOAD_LIMIT} 行则放弃缓存，退化为逐键参数化查询。
 * 缓存不跨批次，否则同批刚写入的行读不到，第二轮就会插一条重复的。</p>
 *
 * @author bory
 */
public final class TargetLookupResolver
{
    private static final Logger log = LoggerFactory.getLogger(TargetLookupResolver.class);

    /** 预载行数上限：超过就不缓存(物料主档 13,129 行远在此内)，免得把目标库整表搬进堆内存 */
    public static final int PRELOAD_LIMIT = 200_000;

    /** 条件列拼键的分隔符：用不可见控制符，列值里不会出现，拼出歧义键的概率为零 */
    private static final String KEY_SEP = String.valueOf((char) 1);

    /** 整体形状：单列取值 + 单表 + 可选 WHERE，一条语句 */
    private static final Pattern SHAPE = Pattern.compile(
            "(?is)^\\s*SELECT\\s+([A-Za-z_][A-Za-z0-9_$]*)\\s+FROM\\s+([A-Za-z_][A-Za-z0-9_$.]*)\\s*(?:WHERE\\s+(.+))?$");

    /** 一个条件：目标列 = {源列} */
    private static final Pattern KEY_PART = Pattern.compile(
            "(?i)^\\s*([A-Za-z_][A-Za-z0-9_$.]*)\\s*=\\s*\\{\\s*([A-Za-z_][A-Za-z0-9_$.]*)\\s*\\}\\s*$");

    /** 不带占位符的条件只允许「列 与 字面量」的等值/不等，杜绝子查询与函数调用 */
    private static final Pattern FIXED_PART = Pattern.compile(
            "(?i)^\\s*[A-Za-z_][A-Za-z0-9_$.]*\\s*(?:=|!=|<>)\\s*(?:'[^']*'|-?\\d+(?:\\.\\d+)?|[A-Za-z_][A-Za-z0-9_$.]*)\\s*$");

    /** 一条 LOOKUP 配置解析后的结构 */
    public static final class Spec
    {
        /** 反查表(可带库名) */
        public final String table;
        /** 取值列 */
        public final String valueColumn;
        /** 条件列(目标列名)，与 placeholders 同序 */
        public final List<String> keyColumns;
        /** 占位的源列名，顺序就是绑定参数的顺序 */
        public final List<String> placeholders;
        /** 不带占位符的字面条件，预载与逐键两条 SQL 都原样带上 */
        public final List<String> fixedPredicates;

        Spec(String table, String valueColumn, List<String> keyColumns, List<String> placeholders, List<String> fixedPredicates)
        {
            this.table = table;
            this.valueColumn = valueColumn;
            this.keyColumns = Collections.unmodifiableList(keyColumns);
            this.placeholders = Collections.unmodifiableList(placeholders);
            this.fixedPredicates = Collections.unmodifiableList(fixedPredicates);
        }

        /**
         * 预载 SQL：条件列一并查回来，键在内存里比。
         * public 是给保存期护栏用的——校验必须跑这条真正会执行的 SQL，不能另拼一条近似的。
         */
        public String preloadSql()
        {
            StringBuilder sql = new StringBuilder("SELECT ");
            for (String k : keyColumns)
            {
                sql.append(k).append(", ");
            }
            sql.append(valueColumn).append(" FROM ").append(table);
            return where(sql, null);
        }

        /** 逐键 SQL：占位符一律换成绑定参数 */
        String keySql()
        {
            StringBuilder sql = new StringBuilder("SELECT ").append(valueColumn).append(" FROM ").append(table);
            return where(sql, keyColumns);
        }

        /** 先拼键列条件(有键时用 = ?)，再拼字面条件；一条 SQL 里两种条件共存时连接词不能写错 */
        private String where(StringBuilder sql, List<String> bindColumns)
        {
            String sep = " WHERE ";
            if (bindColumns != null)
            {
                for (String k : bindColumns)
                {
                    sql.append(sep).append(k).append(" = ?");
                    sep = " AND ";
                }
            }
            for (String f : fixedPredicates)
            {
                sql.append(sep).append(f);
                sep = " AND ";
            }
            return sql.toString();
        }
    }

    /**
     * 解析并校验 LOOKUP 表达式，形状不对直接抛 ServiceException(保存期就红，不留到运行期静默写空值)。
     *
     * @param expression dat_field_function.expression
     * @return 解析出的结构，可用于拼两条 SQL
     */
    public static Spec parse(String expression)
    {
        String raw = expression == null ? "" : expression.trim();
        if (raw.endsWith(";"))
        {
            raw = raw.substring(0, raw.length() - 1).trim();
        }
        if (raw.contains(";") || raw.contains("--") || raw.contains("/*"))
        {
            throw new ServiceException("LOOKUP 表达式不许包含分号、行注释或块注释");
        }
        Matcher m = SHAPE.matcher(raw);
        if (!m.matches())
        {
            throw new ServiceException("LOOKUP 表达式形状不对：只支持「SELECT 单列 FROM 单表 [WHERE 条件]」，"
                    + "条件写成 目标列 = {源列}，例如 SELECT id FROM material_material WHERE code = {part}");
        }
        String table = m.group(2);
        String valueColumn = m.group(1);
        List<String> keyColumns = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();
        List<String> fixed = new ArrayList<>();
        String where = m.group(3);
        if (where != null)
        {
            if (where.contains("(") || where.contains(")"))
            {
                throw new ServiceException("LOOKUP 的 WHERE 里不支持括号分组，请把复合条件拆成多个 AND 或直接写进取数视图");
            }
            for (String part : where.split("(?i)\\s+AND\\s+"))
            {
                Matcher key = KEY_PART.matcher(part);
                if (key.matches())
                {
                    keyColumns.add(key.group(1));
                    placeholders.add(key.group(2));
                    continue;
                }
                if (FIXED_PART.matcher(part).matches())
                {
                    fixed.add(part.trim());
                    continue;
                }
                throw new ServiceException("LOOKUP 的 WHERE 里有不支持的条件: [" + part.trim()
                        + "]；只允许 目标列 = {源列} 或 列 = 字面量");
            }
        }
        if (keyColumns.isEmpty())
        {
            throw new ServiceException("LOOKUP 表达式至少要有一个 {源列} 占位条件，否则每行都会反查出同一批数据");
        }
        return new Spec(table, valueColumn, keyColumns, placeholders, fixed);
    }

    private final IDispatchSqlExecutorService sqlExecutorService;
    private final String sourceName;
    private final String databaseName;
    private final Spec spec;

    /** 预载来的键->值；null 表示不缓存(超行数上限)，逐行回目标库参数化查 */
    private Map<String, Object> cache;
    /** 已尝试过预载，失败就不再重试，免得每行都连一次库 */
    private boolean preloadTried;
    private String lastMissReason;

    public TargetLookupResolver(IDispatchSqlExecutorService sqlExecutorService, String sourceName, String databaseName, Spec spec)
    {
        this.sqlExecutorService = sqlExecutorService;
        this.sourceName = sourceName;
        this.databaseName = databaseName;
        this.spec = spec;
    }

    public Spec spec()
    {
        return spec;
    }

    /** 上一次未命中的原因，供落 dat_run_error 的 error_msg 直接用库里的原话 */
    public String lastMissReason()
    {
        return lastMissReason;
    }

    /**
     * 按源行反查目标值。
     *
     * @param sourceRow 取数结果里的一行(列名大小写不敏感)
     * @return 命中值；未命中返回 null，原因见 {@link #lastMissReason()}
     */
    public Object lookup(Map<String, Object> sourceRow)
    {
        lastMissReason = null;
        List<Object> values = new ArrayList<>(spec.placeholders.size());
        for (String src : spec.placeholders)
        {
            Object v = pick(sourceRow, src);
            if (v == null)
            {
                lastMissReason = "源行里没有占位列 " + src + "(或该列为空)，反查无从取值";
                return null;
            }
            values.add(v);
        }
        preload();
        if (cache != null)
        {
            Object hit = cache.get(keyOf(values));
            if (hit == null)
            {
                lastMissReason = "目标库 " + spec.table + " 里按 " + describe(values) + " 反查不到 " + spec.valueColumn;
            }
            return hit;
        }
        try
        {
            List<Map<String, Object>> rows = sqlExecutorService.lookupRows(sourceName, databaseName, spec.keySql(), values, 2);
            if (rows.isEmpty())
            {
                lastMissReason = "目标库 " + spec.table + " 里按 " + describe(values) + " 反查不到 " + spec.valueColumn;
                return null;
            }
            return rows.get(0).values().iterator().next();
        }
        catch (Exception e)
        {
            log.error("LOOKUP 反查目标库失败: sourceName={}, databaseName={}, table={}",
                    sourceName, databaseName, spec.table, e);
            lastMissReason = "反查目标库失败: " + e.getMessage();
            return null;
        }
    }

    /** 首批把反查表整表读进内存；超上限或读失败则本次运行一律逐键查(宁可慢，不可错) */
    private void preload()
    {
        if (preloadTried)
        {
            return;
        }
        preloadTried = true;
        try
        {
            List<Map<String, Object>> rows = sqlExecutorService.lookupRows(sourceName, databaseName,
                    spec.preloadSql(), Collections.<Object>emptyList(), PRELOAD_LIMIT + 1);
            if (rows.size() > PRELOAD_LIMIT)
            {
                return;
            }
            Map<String, Object> map = new LinkedHashMap<>(Math.max(16, rows.size() * 2));
            for (Map<String, Object> r : rows)
            {
                List<Object> keys = new ArrayList<>(spec.keyColumns.size());
                for (String k : spec.keyColumns)
                {
                    keys.add(pick(r, k));
                }
                String key = keyOf(keys);
                if (key != null)
                {
                    map.putIfAbsent(key, pick(r, spec.valueColumn));
                }
            }
            cache = map;
        }
        catch (Exception e)
        {
            log.warn("LOOKUP 预载目标表失败，退化为逐键查询: sourceName={}, databaseName={}, table={}",
                    sourceName, databaseName, spec.table, e);
            cache = null;
        }
    }

    /** 键拼串：预载侧与逐行侧共用同一个函数，两侧口径不可能漂移 */
    private String keyOf(List<Object> values)
    {
        StringBuilder builder = new StringBuilder();
        for (Object v : values)
        {
            if (v == null)
            {
                return null;
            }
            if (builder.length() > 0)
            {
                builder.append(KEY_SEP);
            }
            builder.append(normalize(v));
        }
        return builder.toString();
    }

    /** 与目标库默认 collation 同口径：忽略首尾空白与大小写，否则库里查得到的行会在内存里算未命中 */
    private static String normalize(Object v)
    {
        return String.valueOf(v).trim().toLowerCase(Locale.ROOT);
    }

    private String describe(List<Object> values)
    {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < spec.placeholders.size(); i++)
        {
            if (i > 0)
            {
                builder.append(", ");
            }
            builder.append(spec.placeholders.get(i)).append('=').append(values.get(i));
        }
        return builder.toString();
    }

    /** 占位/列名取值大小写不敏感：ERP 回来的列名多用结构文档里的大写拼法 */
    private static Object pick(Map<String, Object> row, String column)
    {
        if (row == null || column == null)
        {
            return null;
        }
        if (row.containsKey(column))
        {
            return row.get(column);
        }
        for (Map.Entry<String, Object> e : row.entrySet())
        {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(column))
            {
                return e.getValue();
            }
        }
        return null;
    }
}

