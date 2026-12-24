package com.bory.weaver.constant;

/**
 * 系统集成域常量：令牌状态取值与提示语。
 *
 * <p>本域本轮只有「登记 + 展示」，状态取值直接来自字段字典的列注释，
 * 不做源值（1/0/-1）转换——转换属于对接逻辑，本轮不实现。</p>
 *
 * @author bory
 */
public final class WeaverConstants
{
    private WeaverConstants() { }

    /** 令牌状态：有效（CHAR(1)，字典 WEAVER_TOKEN_STATUS） */
    public static final String STATUS_VALID = "0";

    /** 令牌状态：禁用 */
    public static final String STATUS_DISABLED = "1";

    /** 令牌状态：异常 */
    public static final String STATUS_ERROR = "2";

    /** code 派生分隔符：corp_code:app_key */
    public static final String CODE_SEPARATOR = ":";

    /** 取不到记录时的统一后缀：软删行与错 ID 归到同一句 */
    public static final String NOT_FOUND_MSG = "不存在或已删除，请刷新后重试";

    /** 乐观锁未命中 */
    public static final String CONFLICT_MSG = "已被他人更新，请刷新后重试";

    /** 活行唯一约束 uk_weaver_api_token_code(code, active_flag) 命中 */
    public static final String CODE_DUP_MSG = "同一企业下该应用标识的令牌登记已存在，请刷新后确认，不要重复新建";
}
