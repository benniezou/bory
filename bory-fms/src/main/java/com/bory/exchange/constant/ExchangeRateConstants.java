package com.bory.exchange.constant;

/**
 * 汇率模块常量。
 * <p>
 * 状态值为字符串而非枚举：库表列设计为 VARCHAR，前端字典（erp_exchange_rate_type）
 * 与接口返回都直接使用编码，避免序列化层反复转换。
 * </p>
 *
 * @author bory
 */
public final class ExchangeRateConstants
{
    private ExchangeRateConstants()
    {
    }

    /** 本位币：人民币 */
    public static final String BASE_CURRENCY_CNY = "CNY";

    /** 默认汇率类型：每日汇率 */
    public static final String RATE_TYPE_DAILY = "DAILY";

    /** 启用 / 有效状态值 */
    public static final int FLAG_YES = 1;

    /** 停用 / 无效状态值 */
    public static final int FLAG_NO = 0;

    /** 同步批次：进行中 */
    public static final String SYNC_RUNNING = "RUNNING";

    /** 同步批次：全部成功 */
    public static final String SYNC_SUCCESS = "SUCCESS";

    /** 同步批次：部分成功 */
    public static final String SYNC_PARTIAL = "PARTIAL";

    /** 同步批次：整体失败 */
    public static final String SYNC_FAILED = "FAILED";

    /** 明细结果：成功入库 */
    public static final String RESULT_SUCCESS = "SUCCESS";

    /** 明细结果：失败 */
    public static final String RESULT_FAILED = "FAILED";

    /** 明细结果：已存在跳过（幂等） */
    public static final String RESULT_SKIPPED = "SKIPPED";

    /** 同步锁 key（Redis SETNX） */
    public static final String SYNC_LOCK_KEY = "exchange:sync:lock";

    /** 汇率缓存版本号 key：同步成功后刷新，使旧缓存自然失效 */
    public static final String CACHE_VERSION_KEY = "exchange:cache:version";

    /** 汇率缓存前缀 */
    public static final String RATE_CACHE_PREFIX = "exchange:rate:";

    /** 汇率缓存有效期（秒）：覆盖每日同步间隔并留余量 */
    public static final int RATE_CACHE_TTL_SECONDS = 25 * 60 * 60;

    /** 同步锁兜底过期（秒）：进程崩溃后自动释放 */
    public static final int SYNC_LOCK_TTL_SECONDS = 15 * 60;
}
