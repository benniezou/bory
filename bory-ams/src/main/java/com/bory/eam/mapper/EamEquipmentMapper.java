package com.bory.eam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 设备档案 Mapper。
 *
 * @author bory
 */
public interface EamEquipmentMapper extends BaseMapper<EamEquipment>
{
    /**
     * 可引入资产：B 设备门类、未报废、未引入设备，可按关键字/分类子树过滤。
     *
     * @param query 查询条件
     * @return 候选资产列表
     */
    List<AssetImportCandidateVO> selectImportCandidates(@Param("query") AssetImportQuery query);
}
