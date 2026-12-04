package com.bory.customer.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.customer.contract.domain.CustomerContractChange;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户合约变更记录 Mapper
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface CustomerContractChangeMapper extends BaseMapper<CustomerContractChange>
{
}
