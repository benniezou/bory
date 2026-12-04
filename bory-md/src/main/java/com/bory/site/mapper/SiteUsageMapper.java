package com.bory.site.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.site.domain.SiteUsage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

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
    @Update("UPDATE site_usage SET del_flag = '2', update_time = NOW(), update_by = #{operator} "
            + "WHERE site_id = #{siteId} AND del_flag = '0'")
    int softDeleteBySiteId(@Param("siteId") Long siteId, @Param("operator") String operator);
}
