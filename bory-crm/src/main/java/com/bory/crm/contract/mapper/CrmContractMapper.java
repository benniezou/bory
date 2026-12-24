package com.bory.crm.contract.mapper;

import java.math.BigDecimal;
import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.dto.CrmContractDtos;
import com.bory.crm.contract.vo.CrmContractLineOptionVO;

public interface CrmContractMapper extends BaseMapper<CrmContract>
{
    IPage<CrmContract> selectContractPage(IPage<CrmContract> page, @Param("q") CrmContractDtos.Query query,
            @Param("companyId") Long companyId);

    List<CrmContractLineOptionVO> selectLineOptions(@Param("q") CrmContractDtos.Query query,
            @Param("materialId") Long materialId, @Param("companyId") Long companyId);

    BigDecimal sumOrderedQty(@Param("contractLineId") Long contractLineId);

    CrmContract selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    int countUsableFile(@Param("fileId") Long fileId, @Param("companyId") Long companyId);
}
