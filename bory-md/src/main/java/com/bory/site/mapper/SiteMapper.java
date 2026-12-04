package com.bory.site.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.site.domain.Site;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 地点主档Mapper接口
 * <p>
 * 单表 CRUD 由 MyBatis-Plus BaseMapper 生成，仅两条树维护语句需要手写：
 * 移动节点时的子孙路径重算、带 del_flag 的逻辑删除。
 * Mapper 接口不写 @Mapper，统一由启动类 @MapperScan 的 com.bory.site.mapper 扫描。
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
    @Update("UPDATE site SET node_path = CONCAT(#{newPrefix}, SUBSTRING(node_path, LENGTH(#{oldPrefix}) + 1)), "
            + "node_level = node_level + #{levelDelta}, update_time = NOW() "
            + "WHERE del_flag = '0' AND node_path LIKE CONCAT(#{oldPrefix}, '%')")
    int updateDescendantPaths(@Param("oldPrefix") String oldPrefix,
                              @Param("newPrefix") String newPrefix,
                              @Param("levelDelta") int levelDelta);

    /**
     * 逻辑删除单个地点（update_time 即删除时间，写审计字段）。
     */
    @Update("UPDATE site SET del_flag = '2', update_time = NOW(), update_by = #{operator} "
            + "WHERE id = #{id} AND del_flag = '0'")
    int softDeleteById(@Param("id") Long id, @Param("operator") String operator);
}
