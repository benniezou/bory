package com.bory.gad.eam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.domain.dto.AssetImportQuery;
import com.bory.gad.eam.domain.vo.AssetImportCandidateVO;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 设备档案 Mapper（行主表 md_equipment）。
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

    /**
     * 设备台账分页。BaseMapper 的生成语句带不出 categoryId / categoryName / unit / assetValue
     * （md_equipment 没有这四列），所以分页与详情都走 XML 的 asset_info JOIN。
     *
     * @param page          分页对象
     * @param query         条件载体（equipCode / assetName / assetCode 模糊，status / workshop 精确）
     * @param categoryScope 分类ID范围，null 表示不按分类过滤
     * @return 分页结果
     */
    IPage<EamEquipment> selectEquipmentLedgerPage(IPage<EamEquipment> page,
            @Param("q") EamEquipment query, @Param("categoryScope") List<Long> categoryScope);

    /**
     * 设备台账单行（含派生列）。
     *
     * @param id 设备ID
     * @return 设备档案，不存在返回 null
     */
    EamEquipment selectEquipmentLedgerById(@Param("id") Long id);
}
