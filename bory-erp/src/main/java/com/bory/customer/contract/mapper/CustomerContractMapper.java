package com.bory.customer.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.contract.domain.CustomerContract;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户合约主档 Mapper
 * <p>
 * 过期刷新由 CustomerContractServiceImpl#expireOverdueContracts 逐条完成（需逐条留痕），
 * 不再提供整批 update。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface CustomerContractMapper extends BaseMapper<CustomerContract>
{
}
