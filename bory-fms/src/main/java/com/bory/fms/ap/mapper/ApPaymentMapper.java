package com.bory.fms.ap.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.fms.ap.domain.ApPayment;

public interface ApPaymentMapper extends BaseMapper<ApPayment>
{
    /** 锁定付款行：核销固定「先发票后付款」顺序，防止死锁 */
    @Select("SELECT * FROM fm_ap_payment WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    ApPayment selectForUpdate(@Param("id") Long id);
}
