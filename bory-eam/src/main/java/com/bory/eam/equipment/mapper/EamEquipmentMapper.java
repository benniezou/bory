package com.bory.eam.equipment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.eam.equipment.domain.EamEquipment;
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
     * 设备台账分页。md_equipment 不存 categoryId / categoryName / unit / assetValue，
     * 这些派生列由服务层经资产档案端口批量回填；分类筛选用端口解析出的资产ID范围过滤。
     *
     * @param page       分页对象
     * @param query      条件载体（equipCode / assetName / assetCode 模糊，status / workshop 精确）
     * @param assetScope 资产ID范围，null 表示不按分类过滤；空集合表示无匹配资产
     * @return 分页结果
     */
    IPage<EamEquipment> selectEquipmentLedgerPage(IPage<EamEquipment> page,
            @Param("q") EamEquipment query, @Param("assetScope") List<Long> assetScope);

    /**
     * 设备台账单行。
     *
     * @param id 设备ID
     * @return 设备档案，不存在返回 null
     */
    EamEquipment selectEquipmentLedgerById(@Param("id") Long id);
}
