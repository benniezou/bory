package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnLine;

public interface ScmSupplierAsnLineMapper extends BaseMapper<ScmSupplierAsnLine>
{
    @Select("SELECT * FROM scm_supplier_asn_line WHERE asn_id = #{asnId} ORDER BY line_no, id")
    List<ScmSupplierAsnLine> selectByAsnId(@Param("asnId") Long asnId);

    @Select("SELECT COALESCE(SUM(l.shipment_quantity), 0) FROM scm_supplier_asn_line l "
            + "JOIN scm_supplier_asn a ON a.id = l.asn_id "
            + "WHERE l.order_line_id = #{orderLineId} AND a.asn_status <> 'CANCELLED'")
    java.math.BigDecimal sumActiveShippedQty(@Param("orderLineId") Long orderLineId);
}
