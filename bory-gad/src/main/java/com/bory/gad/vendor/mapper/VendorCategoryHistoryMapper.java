package com.bory.gad.vendor.mapper;

import com.bory.gad.vendor.domain.VendorCategoryHistory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 分类操作历史 Mapper。
 *
 * <p><b>不继承 BaseMapper</b>：分类的改名、移动、启停、删除都会让「路径怎么变的」难以复原，
 * 历史行是唯一的追溯依据。从接口层面去掉 update / delete，比写一百行注释可靠
 * （GAD-BE-04.4.8.11 规范）。
 */
@Mapper
public interface VendorCategoryHistoryMapper {

    /** 追加一条分类历史。 */
    @Insert("INSERT INTO gad_service_provider_category_history ("
            + "id, category_id, operation_code, operation_description, before_snapshot, "
            + "after_snapshot, reason, operator_id, operator_name_snapshot, operated_at) VALUES ("
            + "#{entity.id}, #{entity.categoryId}, #{entity.operationCode}, "
            + "#{entity.operationDescription}, #{entity.beforeSnapshot}, #{entity.afterSnapshot}, "
            + "#{entity.reason}, #{entity.operatorId}, #{entity.operatorNameSnapshot}, "
            + "#{entity.operatedAt})")
    int insertRecord(@Param("entity") VendorCategoryHistory entity);

    /**
     * 某分类的最近操作历史。
     *
     * <p>固定 `LIMIT #{limit}` 且由服务层把 limit 夹到上限：分类的历史行数会随时间线性增长，
     * 不设上限的接口上线半年后就是一次全表扫描。
     */
    @Select("SELECT id, category_id, operation_code, operation_description, before_snapshot, after_snapshot, reason, operator_id, operator_name_snapshot, operated_at FROM gad_service_provider_category_history "
            + "WHERE category_id = #{categoryId} "
            + "ORDER BY operated_at DESC, id DESC "
            + "LIMIT #{limit}")
    List<VendorCategoryHistory> selectByCategoryId(@Param("categoryId") Long categoryId,
                                                              @Param("limit") int limit);
}
