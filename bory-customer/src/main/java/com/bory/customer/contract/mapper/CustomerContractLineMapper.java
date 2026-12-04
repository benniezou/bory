package com.bory.customer.contract.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.contract.domain.CustomerContractLine;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 客户合约明细 Mapper
 * <p>
 * 额度校验依赖两条自定义 SQL：行锁读取（FOR UPDATE，防并发超卖）与
 * 实时占用聚合（排除已作废订单，软删行不计）。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface CustomerContractLineMapper extends BaseMapper<CustomerContractLine>
{
    /**
     * 行锁读取合约明细：下单/改单事务内调用，配合 SUM 校验防并发超卖。
     */
    @Select("select * from customer_contract_line where id = #{id} and del_flag = '0' for update")
    CustomerContractLine selectForUpdate(@Param("id") Long id);

    /**
     * 合约明细已占用数量：销售订单行（含草稿）实时聚合，作废订单不计。
     * <p>
     * 末尾 FOR UPDATE 强制当前读：RR 隔离级别下普通聚合是快照读，
     * 拿锁后可能看不到并发事务刚插入的订单行，导致超卖。
     * </p>
     */
    @Select("select ifnull(sum(l.order_qty), 0) from sales_order_line l "
            + "join sales_order o on o.id = l.order_id and o.del_flag = '0' and o.order_status <> 'CANCELLED' "
            + "where l.contract_line_id = #{contractLineId} and l.del_flag = '0' for update")
    BigDecimal sumOrderedQty(@Param("contractLineId") Long contractLineId);

    /**
     * 合约明细已占用数量（只读，不锁行）：仅用于导入预检，不参与最终额度校验。
     * <p>
     * 导入先做批量的逐行校验，最终额度仍由 createOrder → ContractQuotaValidator 加锁判定，
     * 因此这里不加 FOR UPDATE，避免与下单事务的「先锁合约行、再聚合订单行」形成反向锁序。
     * </p>
     */
    @Select("select ifnull(sum(l.order_qty), 0) from sales_order_line l "
            + "join sales_order o on o.id = l.order_id and o.del_flag = '0' and o.order_status <> 'CANCELLED' "
            + "where l.contract_line_id = #{contractLineId} and l.del_flag = '0'")
    BigDecimal sumOrderedQtyReadOnly(@Param("contractLineId") Long contractLineId);

    /**
     * 某客户当前有效的合约行选项（下单选择用）：仅返回 ACTIVE 且在有效期内的合约。
     */
    @Select("<script>"
            + "select l.id, l.contract_id as contractId, c.system_code as systemCode, c.contract_no as contractNo, "
            + "       l.material_id as materialId, l.material_code as materialCode, l.material_name as materialName, "
            + "       l.spec_model as specModel, l.base_unit_id as baseUnitId, l.base_uom as baseUom, "
            + "       l.contract_qty as contractQty, l.contract_price as contractPrice, l.is_tax_included as isTaxIncluded, "
            + "       l.import_forbidden as importForbidden, "
            + "       c.tax_rate as taxRate, c.valid_to as validTo, l.line_no as lineNo "
            + "  from customer_contract_line l "
            + "  join customer_contract c on c.id = l.contract_id and c.del_flag = '0' "
            + "       and c.contract_status = 'ACTIVE' and curdate() between c.valid_from and c.valid_to "
            + " where l.del_flag = '0' and c.customer_id = #{customerId} "
            + "<if test='materialId != null'> and l.material_id = #{materialId} </if>"
            + " order by c.valid_to, l.line_no"
            + "</script>")
    List<ContractLineOption> selectActiveLineOptions(@Param("customerId") Long customerId,
            @Param("materialId") Long materialId);

    /**
     * 物理删除某合约全部明细：仅用于草稿合约编辑重建（草稿可重排行号，不留软删残留）。
     */
    @Delete("delete from customer_contract_line where contract_id = #{contractId}")
    int deleteByContractIdPhysical(@Param("contractId") Long contractId);
}
