package com.bory.weaver.constant;

/**
 * 系统集成域用到的字典类型代码（对应 平台字典 sys_dict_type.code）。
 *
 * <p>按 00 第三节：新模块自定义的字典代码一律大写 + 下划线 + 本域语义。
 * 本轮不写 sys_dict 种子 SQL（需读库取空位，用户禁止），这两个代码只在
 * 报告与本类里登记，前端下拉取值按页面内联写法给出。</p>
 *
 * @author bory
 */
public final class WeaverDictCodes
{
    private WeaverDictCodes() { }

    /** 令牌状态：0有效 1禁用 2异常 */
    public static final String WEAVER_TOKEN_STATUS = "WEAVER_TOKEN_STATUS";

    /** 授权类型：字典未给取值清单，取值待补 */
    public static final String WEAVER_GRANT_TYPE = "WEAVER_GRANT_TYPE";
}
