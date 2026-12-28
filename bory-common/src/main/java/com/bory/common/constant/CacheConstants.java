package com.bory.common.constant;

/**
 * 缓存的key 常量
 * 
 * @author bory
 */
public class CacheConstants
{
    /**
     * 登录用户 redis key
     */
    public static final String LOGIN_TOKEN_KEY = "login_tokens:";

    /**
     * 验证码 redis key
     */
    public static final String CAPTCHA_CODE_KEY = "captcha_codes:";

    /**
     * 参数管理 cache key
     */
    public static final String SYS_CONFIG_KEY = "sys_config:";

    /**
     * 字典管理 cache key
     */
    public static final String SYS_DICT_KEY = "sys_dict:";

    /**
     * 参数配置负缓存 key（独立前缀，避免与真实配置键冲突）
     */
    public static final String SYS_CONFIG_NIL_KEY = "sys_config_nil:";

    /**
     * 字典负缓存 key（独立前缀，避免与真实字典类型冲突）
     */
    public static final String SYS_DICT_NIL_KEY = "sys_dict_nil:";

    /**
     * 参数/字典缓存兜底过期时间（小时）：变更时主动清缓存，TTL 仅防清理遗漏长期驻留
     */
    public static final int CACHE_FALLBACK_TTL_HOURS = 24;

    /**
     * 未知 key 负缓存过期时间（分钟）：短时防穿透，写入/变更时主动清除，过期后自动回源
     */
    public static final int CACHE_NEGATIVE_TTL_MINUTES = 5;

    /**
     * 防重提交 redis key
     */
    public static final String REPEAT_SUBMIT_KEY = "repeat_submit:";

    /**
     * 业务幂等状态键前缀（单键承载 IN_PROGRESS 处理中锁与 COMPLETED 成功响应快照；单机为进程内 Map 键前缀）
     */
    public static final String IDEMPOTENCY_STATE_KEY = "idempotency_state:";

    /**
     * 限流 redis key
     */
    public static final String RATE_LIMIT_KEY = "rate_limit:";

    /**
     * 登录账户密码错误次数 redis key
     */
    public static final String PWD_ERR_CNT_KEY = "pwd_err_cnt:";
}
