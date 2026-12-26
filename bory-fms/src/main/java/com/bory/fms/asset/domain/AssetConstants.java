package com.bory.fms.asset.domain;

import java.time.ZoneId;
import java.util.Set;

/**
 * 资产模块常量
 *
 * @author bory
 * @date 2026-12-02
 */
public final class AssetConstants
{
    /**
     * 业务时区：当前月/当天等日期边界按北京时间判定，避免 UTC 部署时月初/跨日误判
     */
    public static final ZoneId BIZ_ZONE = ZoneId.of("Asia/Shanghai");

    /** 取得方式默认值：内购（国内采购），导入留空与采购收货转固未指定时兜底 */
    public static final String DEFAULT_ACQUISITION_TYPE = "DOMESTIC";

    /** 取得方式白名单：内购（国内采购）/ 外购（国外采购）/ 投入（投资投入），字典 erp_asset_source_type */
    public static final Set<String> ALLOWED_ACQUISITION_TYPES = Set.of("DOMESTIC", "OVERSEAS", "CONTRIBUTED");

    private AssetConstants()
    {
    }
}
