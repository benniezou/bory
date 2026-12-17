package com.bory.gad.resource.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationConfirmRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationReviewRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationUpsertRequest;
import com.bory.gad.resource.allocation.vo.ResourceAllocationApplicationVO;

/** 办公资源分配申请服务（gad_resource_allocation_application / line）。 */
public interface IResourceAllocationApplicationService {

    IPage<ResourceAllocationApplicationVO> page(ResourceAllocationApplicationQuery query);

    ResourceAllocationApplicationVO detail(Long companyId, Long id);

    String create(ResourceAllocationApplicationUpsertRequest request, String rawKey);

    void update(Long id, ResourceAllocationApplicationUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, ResourceAllocationApplicationReviewRequest request, String rawKey);

    void confirm(Long companyId, Long id, ResourceAllocationApplicationConfirmRequest request, String rawKey);

    void withdraw(Long companyId, Long id, ResourceAllocationApplicationActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ResourceAllocationApplicationActionRequest request, String rawKey);
}
