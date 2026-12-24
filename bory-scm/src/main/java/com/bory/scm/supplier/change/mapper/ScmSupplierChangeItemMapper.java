package com.bory.scm.supplier.change.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeItem;

public interface ScmSupplierChangeItemMapper extends BaseMapper<ScmSupplierChangeItem>
{
    @Select("SELECT * FROM scm_supplier_change_item WHERE change_id = #{changeId} ORDER BY id ASC")
    List<ScmSupplierChangeItem> selectByChangeId(@Param("changeId") Long changeId);

    @Delete("DELETE FROM scm_supplier_change_item WHERE change_id = #{changeId}")
    int deleteByChangeId(@Param("changeId") Long changeId);
}
