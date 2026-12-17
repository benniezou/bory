package com.bory.gad.resource.usage.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.usage.dto.ResourceLoanActionRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanQuery;
import com.bory.gad.resource.usage.dto.ResourceLoanReturnRequest;
import com.bory.gad.resource.usage.dto.ResourceLoanUpsertRequest;
import com.bory.gad.resource.usage.vo.ResourceLoanVO;

/**
 * 办公资源借用服务。
 */
public interface IResourceLoanService {

    IPage<ResourceLoanVO> page(ResourceLoanQuery query);

    ResourceLoanVO detail(Long companyId, Long id);

    String create(ResourceLoanUpsertRequest request, String rawKey);

    void update(Long id, ResourceLoanUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void reject(Long companyId, Long id, ResourceLoanActionRequest request, String rawKey);

    void returnLoan(Long companyId, Long id, ResourceLoanReturnRequest request, String rawKey);

    void overdue(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, ResourceLoanActionRequest request, String rawKey);
}
