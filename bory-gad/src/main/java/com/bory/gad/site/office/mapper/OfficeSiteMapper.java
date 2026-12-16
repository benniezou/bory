package com.bory.gad.site.office.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.site.office.domain.OfficeSite;
import com.bory.gad.site.office.vo.OfficeSitePurposeOptionVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 办公场所档案 Mapper。
 *
 * <p>只保留一个手写查询：用途下拉直接读 GAD 业务字典
 * （gad_dict_type.dict_code = 'gad_place_usage'）。
 * 不把六类用途硬编码进 Java，也不跨模块读其他业务表。
 */
@Mapper
public interface OfficeSiteMapper extends BaseMapper<OfficeSite> {

    @Select("SELECT i.item_code AS id, "
            + "       i.item_name AS label, "
            + "       i.item_code AS code, "
            + "       0 AS disabled "
            + "FROM gad_dict_item i "
            + "JOIN gad_dict_type t ON t.id = i.dict_type_id "
            + "WHERE t.dict_code = 'gad_place_usage' "
            + "  AND t.status = 'ACTIVE' "
            + "  AND i.status = 'ACTIVE' "
            + "ORDER BY i.sort_order, i.item_code")
    List<OfficeSitePurposeOptionVO> selectPurposeOptions();
}
