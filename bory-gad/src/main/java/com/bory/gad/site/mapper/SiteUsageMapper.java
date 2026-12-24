package com.bory.gad.site.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.site.domain.SiteUsage;
import org.apache.ibatis.annotations.Param;

/**
 * 地点用途配置Mapper接口
 *
 * @author bory
 * @date 2026-11-30
 */
public interface SiteUsageMapper extends BaseMapper<SiteUsage>
{
    /**
     * 按地点整体逻辑删除用途配置（保存时先删后建）。
     */
    int softDeleteBySiteId(@Param("siteId") Long siteId, @Param("operator") String operator);
}
