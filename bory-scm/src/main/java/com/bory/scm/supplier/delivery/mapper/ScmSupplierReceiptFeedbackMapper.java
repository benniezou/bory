package com.bory.scm.supplier.delivery.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.delivery.domain.ScmSupplierReceiptFeedback;

public interface ScmSupplierReceiptFeedbackMapper extends BaseMapper<ScmSupplierReceiptFeedback>
{
    @Select("SELECT * FROM scm_supplier_receipt_feedback WHERE source_system = #{sourceSystem} "
            + "AND source_event_id = #{sourceEventId} LIMIT 1")
    ScmSupplierReceiptFeedback selectBySourceEvent(@Param("sourceSystem") String sourceSystem,
            @Param("sourceEventId") String sourceEventId);

    @Select("SELECT * FROM scm_supplier_receipt_feedback WHERE asn_id = #{asnId} ORDER BY received_at, id")
    List<ScmSupplierReceiptFeedback> selectByAsnId(@Param("asnId") Long asnId);
}
