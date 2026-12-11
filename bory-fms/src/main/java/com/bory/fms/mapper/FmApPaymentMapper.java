package com.bory.fms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.fms.domain.FmApPayment;

public interface FmApPaymentMapper extends BaseMapper<FmApPayment>
{
    /** 锁定付款行：核销固定「先发票后付款」顺序，防止死锁 */
    @Select("SELECT * FROM fm_ap_payment WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    FmApPayment selectForUpdate(@Param("id") Long id);
}
