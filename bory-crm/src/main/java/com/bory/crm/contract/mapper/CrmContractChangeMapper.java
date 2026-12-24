package com.bory.crm.contract.mapper;

import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.domain.CrmContractChange;

public interface CrmContractChangeMapper extends BaseMapper<CrmContractChange>
{
    CrmContractChange selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    List<CrmContractChange> selectByContractId(@Param("contractId") Long contractId, @Param("companyId") Long companyId);

    int countOpenChanges(@Param("contractId") Long contractId, @Param("companyId") Long companyId);

    int selectMaxChangeSeq(@Param("contractId") Long contractId, @Param("companyId") Long companyId);
}
