package com.bory.gad.base.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.contract.domain.Contract;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ContractMapper extends BaseMapper<Contract> {
}
