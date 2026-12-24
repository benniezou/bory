package com.bory.crm.contract.mapper;

import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.domain.CrmContractApproval;

public interface CrmContractApprovalMapper extends BaseMapper<CrmContractApproval>
{
    List<CrmContractApproval> selectByContractId(@Param("contractId") Long contractId,
            @Param("companyId") Long companyId);

    int selectMaxRound(@Param("contractId") Long contractId, @Param("changeId") Long changeId,
            @Param("companyId") Long companyId);

    CrmContractApproval selectLatestContractApproval(@Param("contractId") Long contractId,
            @Param("companyId") Long companyId);
}
