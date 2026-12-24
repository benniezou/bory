package com.bory.gad.site.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.site.domain.Site;
import org.apache.ibatis.annotations.Param;

/**
 * 地点主档Mapper接口
 * <p>
 * 单表 CRUD 由 MyBatis-Plus BaseMapper 生成，仅两条树维护语句需要手写：
 * 移动节点时的子孙路径重算、带 del_flag 的逻辑删除。
 * Mapper 接口不写 @Mapper，统一由启动类 @MapperScan 的 com.bory.gad.site.mapper 扫描。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface SiteMapper extends BaseMapper<Site>
{
    /**
     * 批量重算当前节点及全部子孙的物化路径与层级。
     * oldPrefix 必须以 "/" 结尾（如 /0/1/），保证只匹配真正的子孙前缀。
     */
    int updateDescendantPaths(@Param("oldPrefix") String oldPrefix,
                              @Param("newPrefix") String newPrefix,
                              @Param("levelDelta") int levelDelta);

    /**
     * 批量回填当前节点及全部子孙的所属领域（兼容历史空领域节点首次挂入领域树）。
     */
    int updateDescendantDomains(@Param("prefix") String prefix, @Param("domainCode") String domainCode);

    /**
     * 逻辑删除单个地点（update_time 即删除时间，写审计字段）。
     */
    int softDeleteById(@Param("id") Long id, @Param("operator") String operator);

    /**
     * 全量编码占用检查（包含逻辑删除行）：地点编码删除后不再复用。
     */
    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM gad_site WHERE site_code = #{siteCode}")
    long countAnyByCode(@Param("siteCode") String siteCode);

    /**
     * 某上级下全部子节点编码（包含逻辑删除行），用于并发安全取号。
     */
    @org.apache.ibatis.annotations.Select("SELECT site_code FROM gad_site WHERE parent_id = #{parentId}")
    java.util.List<String> selectAllChildCodes(@Param("parentId") Long parentId);

    /**
     * 系统顶级领域根（parent_id=0 且未删除）编码占用检查。
     */
    @org.apache.ibatis.annotations.Select("SELECT COUNT(*) FROM gad_site WHERE site_code = #{siteCode} AND del_flag = '0'")
    long countActiveByCode(@Param("siteCode") String siteCode);
}
