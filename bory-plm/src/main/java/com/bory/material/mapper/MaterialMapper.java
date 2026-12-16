package com.bory.material.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.material.domain.Material;
import com.bory.material.domain.vo.MaterialDuplicateGroupVO;
import org.apache.ibatis.annotations.Param;

/**
 * 物料主档Mapper接口
 * <p>
 * 继承 MyBatis-Plus BaseMapper，单表 CRUD 全部由框架生成；取号守卫与重复物料
 * 检测报告使用自定义 SQL（见 mapper/md/MaterialMapper.xml）。
 * 逻辑删除走 del_flag（全局 0 存在 / 2 删除），由实体上的 @TableLogic 启用；
 * 自定义 SQL 不带 @TableLogic 语义，需显式过滤 del_flag = '0'（取号守卫除外，
 * 其口径含逻辑删除行——删号不释放唯一键）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface MaterialMapper extends BaseMapper<Material>
{
    /**
     * 取号守卫（Q062 / BORY-12-0135）：查指定编码前缀下存量最大流水。
     * 逻辑删除行不排除——删号不释放唯一键，口径同 Q048 selectMaxMoSerial。
     *
     * @param prefix 编码前缀（如 MAT-202612-，流水段之前）
     * @return 该前缀下最大流水，无存量返回 null
     */
    Long selectMaxMaterialSerial(@Param("prefix") String prefix);

    /**
     * 重复物料分组分页查询（Q053 / BORY-12-0126）：按 名称+规格+基本单位 聚合，
     * 仅返回有效物料且组内条数大于 1 的组，条数多者靠前。page 必须是第一个参数（MP 分页拦截器约定）。
     *
     * @param page    分页参数（拦截器改写 SQL 并回填 total）
     * @param keyword 物料名称模糊过滤，空则不过滤
     * @return 当前页的重复分组（不含成员明细，成员由 {@link #selectDuplicateMembers} 补齐）
     */
    List<MaterialDuplicateGroupVO> selectDuplicateGroupPage(IPage<MaterialDuplicateGroupVO> page,
            @Param("keyword") String keyword);

    /**
     * 按名称批量取重复分组下的物料明细（含名称相同但规格/单位不同的邻近行，
     * 由服务层按组键二次过滤；用名称 IN 命中 idx，避免元组 IN 无法走索引）。
     *
     * @param names 分组名称集合（非空）
     * @return 有效物料明细，按名称/规格/单位/编码排序
     */
    List<Material> selectDuplicateMembers(@Param("names") List<String> names);
}
