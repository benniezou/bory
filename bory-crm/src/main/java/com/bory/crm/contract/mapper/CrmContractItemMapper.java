package com.bory.crm.contract.mapper;

import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.domain.CrmContractItem;

public interface CrmContractItemMapper extends BaseMapper<CrmContractItem>
{
    List<CrmContractItem> selectByContractId(@Param("contractId") Long contractId,
            @Param("companyId") Long companyId);

    int deleteByContract(@Param("contractId") Long contractId, @Param("companyId") Long companyId);

    int deleteItem(@Param("id") Long id, @Param("contractId") Long contractId, @Param("companyId") Long companyId);
}
