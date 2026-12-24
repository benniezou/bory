package com.bory.customer.contract.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.contract.domain.CustomerContractLine;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    CustomerContractLine selectForUpdate(@Param("id") Long id);

    /**
     * 合约明细已占用数量：销售订单行（含草稿）实时聚合，作废订单不计。
     * <p>
     * 末尾 FOR UPDATE 强制当前读：RR 隔离级别下普通聚合是快照读，
     * 拿锁后可能看不到并发事务刚插入的订单行，导致超卖。
     * </p>
     */
    BigDecimal sumOrderedQty(@Param("contractLineId") Long contractLineId);

    /**
     * 合约明细已占用数量（只读，不锁行）：仅用于导入预检，不参与最终额度校验。
     * <p>
     * 导入先做批量的逐行校验，最终额度仍由 createOrder → ContractQuotaValidator 加锁判定，
     * 因此这里不加 FOR UPDATE，避免与下单事务的「先锁合约行、再聚合订单行」形成反向锁序。
     * </p>
     */
    BigDecimal sumOrderedQtyReadOnly(@Param("contractLineId") Long contractLineId);

    /**
     * 某客户当前有效的合约行选项（下单选择用）：仅返回 ACTIVE 且在有效期内的合约。
     */
    List<ContractLineOption> selectActiveLineOptions(@Param("customerId") Long customerId,
            @Param("materialId") Long materialId);

    /**
     * 物理删除某合约全部明细：仅用于草稿合约编辑重建（草稿可重排行号，不留软删残留）。
     */
    int deleteByContractIdPhysical(@Param("contractId") Long contractId);
}
