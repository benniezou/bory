package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsQcRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 委外质检记录表 Mapper，对应数据库表 os_qc_record。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsQcRecordMapper extends BaseMapper<OsQcRecord>
{
    /**
     * 按质检记录ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM os_qc_record WHERE id = #{id} FOR UPDATE")
    OsQcRecord selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按收货明细ID查询质检记录，不存在返回 null。
     */
    @Select("SELECT * FROM os_qc_record WHERE receipt_detail_id = #{receiptDetailId}")
    OsQcRecord selectByReceiptDetailId(@Param("receiptDetailId") Long receiptDetailId);
}
