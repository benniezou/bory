package com.bory.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.purchase.domain.SupplierMaterial;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 供应商物料供货能力 Mapper
 *
 * @author bory
 * @date 2026-11-29
 */
public interface SupplierMaterialMapper extends BaseMapper<SupplierMaterial>
{
    /**
     * 加行锁读取供货关系：保存价格/分配策略前先锁住，避免并发改资格造成脏写
     */
    @Select("select * from supplier_capability where id = #{id} and del_flag = '0' for update")
    SupplierMaterial selectByIdForUpdate(@Param("id") Long id);
}
