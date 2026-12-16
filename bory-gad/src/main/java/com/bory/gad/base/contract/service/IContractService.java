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

    ContractVO detail(Long companyId, Long id);

    List<ContractVersionVO> versions(Long companyId, Long id);

    List<ContractVO> expiring(Long companyId, Integer days);

    String create(ContractUpsertRequest request, String rawKey);

    void update(ContractUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void approve(Long companyId, Long id, String comment, String rawKey);

    void reject(Long companyId, Long id, String reason, String rawKey);

    void terminate(Long companyId, Long id, String reason, String rawKey);

    void close(Long companyId, Long id, String reason, String rawKey);
}
