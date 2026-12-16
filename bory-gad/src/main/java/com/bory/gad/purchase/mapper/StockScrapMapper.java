package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.StockScrap;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StockScrapMapper extends BaseMapper<StockScrap> {

    /** 整单冲销回写：仅已处置的报废单可转 REVERSED。 */
    @Update("UPDATE gad_stock_scrap SET status = 'REVERSED'"
            + " WHERE id = #{id} AND company_id = #{companyId} AND status = 'POSTED'")
    int markReversed(@Param("companyId") Long companyId, @Param("id") Long id);
}
