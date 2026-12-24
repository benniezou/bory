package com.bory.scm.supplier.master.mapper;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.master.domain.ScmSupplierCategoryRel;

public interface ScmSupplierCategoryRelMapper extends BaseMapper<ScmSupplierCategoryRel>
{
    @Update("UPDATE scm_supplier_category_rel SET is_current = 0, expire_at = #{now} "
            + "WHERE supplier_id = #{supplierId} AND is_current = 1")
    int expireCurrent(@Param("supplierId") Long supplierId, @Param("now") LocalDateTime now);
}
