package com.bory.gad.base.contract.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.contract.dto.ContractQuery;
import com.bory.gad.base.contract.dto.ContractUpsertRequest;
import com.bory.gad.base.contract.vo.ContractVO;
import com.bory.gad.base.contract.vo.ContractVersionVO;

import java.util.List;

/** 行政合同档案服务（GAD-01.04）。 */
public interface IContractService {

    IPage<ContractVO> page(ContractQuery query);

    ContractVO detail( Long id);

    List<ContractVersionVO> versions( Long id);

    List<ContractVO> expiring( Integer days);

    String create(ContractUpsertRequest request, String rawKey);

    void update(ContractUpsertRequest request, String rawKey);

    void submit( Long id, String rawKey);

    void approve( Long id, String comment, String rawKey);

    void reject( Long id, String reason, String rawKey);

    void terminate( Long id, String reason, String rawKey);

    void close( Long id, String reason, String rawKey);
}
