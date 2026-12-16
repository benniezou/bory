package com.bory.fms.ar.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.fms.ar.domain.ArReceipt;

public interface ArReceiptMapper extends BaseMapper<ArReceipt>
{
    /** 锁定收款行：核销固定「先发票后收款」顺序，防止死锁 */
    @Select("SELECT * FROM fm_ar_receipt WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    ArReceipt selectForUpdate(@Param("id") Long id);
}
