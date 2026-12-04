package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.InvOutsideTransaction;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 外协仓库存事务流水表 Mapper，对应数据库表 inv_outside_transaction。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface InvOutsideTransactionMapper extends BaseMapper<InvOutsideTransaction>
{
    /**
     * 按幂等键查询流水，不存在返回 null。
     */
    @Select("SELECT * FROM inv_outside_transaction WHERE idempotent_key = #{idempotentKey}")
    InvOutsideTransaction selectByIdempotentKey(@Param("idempotentKey") String idempotentKey);

    /**
     * 幂等插入，返回 0 表示重复键被忽略。
     * <p>调用方必须自行预置 id / qty / bizType / bizNo / txnTime 等 NOT NULL 字段：
     * INSERT IGNORE 会把这些违反降级为 warning 并写入隐式默认值，不会抛异常。</p>
     */
    @Insert("INSERT IGNORE INTO inv_outside_transaction (id, idempotent_key, txn_type, direction, warehouse_site_id, supplier_id, "
          + "material_id, material_code, material_name, lot_no, location_site_id, qty, unit_cost, before_qty, after_qty, "
          + "biz_type, biz_no, doc_id, doc_line_id, operator, txn_time, create_by, create_time) VALUES (#{id}, #{idempotentKey}, "
          + "#{txnType}, #{direction}, #{warehouseSiteId}, #{supplierId}, #{materialId}, #{materialCode}, #{materialName}, "
          + "#{lotNo}, #{locationSiteId}, #{qty}, #{unitCost}, #{beforeQty}, #{afterQty}, #{bizType}, #{bizNo}, #{docId}, "
          + "#{docLineId}, #{operator}, #{txnTime}, #{createBy}, now())")
    int insertIgnore(InvOutsideTransaction txn);
}
