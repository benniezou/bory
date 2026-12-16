package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ItemCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ItemCategoryMapper extends BaseMapper<ItemCategory> {

    @Select("SELECT COUNT(1) FROM gad_item_category WHERE category_code = #{categoryCode} AND del_flag = '0'")
    long countSameCode(@Param("categoryCode") String categoryCode);

    @Select("SELECT COUNT(1) FROM gad_item_category WHERE company_id = #{companyId} AND parent_id = #{parentId} AND del_flag = '0'")
    long countChildren(@Param("companyId") Long companyId, @Param("parentId") Long parentId);

    @Select("SELECT COUNT(1) FROM gad_item_category WHERE company_id = #{companyId} AND parent_id = #{parentId}")
    long countChildrenIncludeDeleted(@Param("companyId") Long companyId, @Param("parentId") Long parentId);
}
