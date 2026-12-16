package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockTransfer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StockTransferMapper extends BaseMapper<StockTransfer> {

    /** 整单冲销回写：仅已完成的调拨单可转 REVERSED。 */
    @Update("UPDATE gad_stock_transfer SET status = 'REVERSED', updated_at = NOW(3)"
            + " WHERE id = #{id} AND company_id = #{companyId} AND status = 'COMPLETED'")
    int markReversed(@Param("companyId") Long companyId, @Param("id") Long id);
}
