package com.bory.scm.supplier.site.mapper;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteUsage;

public interface ScmSupplierSiteUsageMapper extends BaseMapper<ScmSupplierSiteUsage>
{
    @Select("SELECT COUNT(1) FROM scm_supplier_site_usage WHERE supplier_site_id = #{siteId} "
            + "AND usage_code = 'SHIPPING' AND is_current = 1")
    int countCurrentShippingUsage(@Param("siteId") Long siteId);

    @Update("UPDATE scm_supplier_site_usage SET is_current = 0, expire_at = #{now} "
            + "WHERE supplier_site_id = #{siteId} AND is_current = 1")
    int expireCurrentBySite(@Param("siteId") Long siteId, @Param("now") LocalDateTime now);

    @Update("UPDATE scm_supplier_site_usage SET is_current = 0, expire_at = #{now} "
            + "WHERE id = #{id} AND is_current = 1")
    int expireById(@Param("id") Long id, @Param("now") LocalDateTime now);
}
