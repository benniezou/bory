package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnVersion;

public interface ScmSupplierAsnVersionMapper extends BaseMapper<ScmSupplierAsnVersion>
{
    @Select("SELECT * FROM scm_supplier_asn_version WHERE asn_id = #{asnId} ORDER BY version_no, id")
    List<ScmSupplierAsnVersion> selectByAsnId(@Param("asnId") Long asnId);

    @Select("SELECT COALESCE(MAX(version_no), 0) FROM scm_supplier_asn_version WHERE asn_id = #{asnId}")
    int selectMaxVersionNo(@Param("asnId") Long asnId);
}
