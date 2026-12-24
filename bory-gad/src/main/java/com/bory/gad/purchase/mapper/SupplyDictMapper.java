package com.bory.gad.purchase.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 行政字典读取（单位等），只查启用项。 */
@Mapper
public interface SupplyDictMapper {

    @Select("SELECT COUNT(1) FROM gad_dict_item i JOIN gad_dict_type t ON t.id = i.dict_type_id"
            + " WHERE t.dict_code = #{dictCode} AND i.item_code = #{itemCode}"
            + " AND i.status = 'ACTIVE' AND t.status = 'ACTIVE'")
    long countActiveItem(@Param("dictCode") String dictCode, @Param("itemCode") String itemCode);

    /** 字典项列表：只查启用项。 */
    @Select("SELECT i.item_code AS itemCode, i.item_name AS itemName, i.is_default AS isDefault,"
            + " i.sort_order AS sortOrder, i.extra_value AS extraValue, i.id AS id"
            + " FROM gad_dict_item i JOIN gad_dict_type t ON t.id = i.dict_type_id"
            + " WHERE t.dict_code = #{dictCode} AND t.status = 'ACTIVE' AND i.status = 'ACTIVE'"
            + " ORDER BY i.sort_order, i.item_code")
    List<Map<String, Object>> selectActiveItemsAllCompanies(@Param("dictCode") String dictCode);
}

