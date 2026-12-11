package com.bory.fms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.fms.domain.FmArInvoice;

public interface FmArInvoiceMapper extends BaseMapper<FmArInvoice>
{
    /** 锁定发票行：过账/红冲/核销共用，串行化同一发票的余额写入 */
    @Select("SELECT * FROM fm_ar_invoice WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    FmArInvoice selectForUpdate(@Param("id") Long id);
}
