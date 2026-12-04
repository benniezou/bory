package com.bory.asset.domain;

import java.time.ZoneId;

/**
 * 资产模块常量
 *
 * @author bory
 * @date 2026-12-02
 */
public final class AssetConstants
{
    /**
     * 默认公司ID（V1 单公司写死 1；引入多公司时改为从登录上下文取，
     * 并同步调整各唯一索引与区域删除守卫 SQL 的公司过滤）
     */
    public static final long DEFAULT_COMPANY_ID = 1L;

    /**
     * 业务时区：当前月/当天等日期边界按北京时间判定，避免 UTC 部署时月初/跨日误判
     */
    public static final ZoneId BIZ_ZONE = ZoneId.of("Asia/Shanghai");

    private AssetConstants()
    {
    }
}
