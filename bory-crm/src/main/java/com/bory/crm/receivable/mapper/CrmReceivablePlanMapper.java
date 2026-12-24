package com.bory.crm.receivable.mapper;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.dto.CrmReceivableDtos;
import com.bory.crm.receivable.vo.CrmReceivableContractRefVO;

public interface CrmReceivablePlanMapper extends BaseMapper<CrmReceivablePlan>
{
    IPage<CrmReceivablePlan> selectPlanPage(IPage<CrmReceivablePlan> page,
            @Param("q") CrmReceivableDtos.PlanQuery query, @Param("companyId") Long companyId);

    IPage<CrmReceivablePlan> selectOverduePage(IPage<CrmReceivablePlan> page,
            @Param("q") CrmReceivableDtos.OverdueQuery query, @Param("companyId") Long companyId,
            @Param("today") LocalDate today);

    CrmReceivablePlan selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    int countByContractInstallment(@Param("contractId") Long contractId,
            @Param("installmentNo") Integer installmentNo, @Param("excludeId") Long excludeId);

    CrmReceivableContractRefVO selectContract(@Param("id") Long id, @Param("companyId") Long companyId);

    List<CrmReceivableContractRefVO> selectContractsByIds(@Param("ids") Collection<Long> ids,
            @Param("companyId") Long companyId);
}
