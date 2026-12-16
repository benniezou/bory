package com.bory.gad.base.contract.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.contract.domain.ContractVersion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ContractVersionMapper extends BaseMapper<ContractVersion> {
}
