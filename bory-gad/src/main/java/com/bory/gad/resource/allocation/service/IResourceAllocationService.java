package com.bory.gad.resource.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.allocation.dto.ResourceAllocationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationHistoryQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationQuery;
import com.bory.gad.resource.allocation.vo.ResourceAllocationHistoryVO;
import com.bory.gad.resource.allocation.vo.ResourceAllocationVO;

/** 办公资源正式分配关系服务（gad_resource_allocation / department / allocation_history）。 */
public interface IResourceAllocationService {

    IPage<ResourceAllocationVO> page(ResourceAllocationQuery query);

    ResourceAllocationVO detail(Long companyId, Long id);

    void end(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey);

    void recall(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey);

    void expire(Long companyId, Long id, ResourceAllocationActionRequest request, String rawKey);

    IPage<ResourceAllocationHistoryVO> history(ResourceAllocationHistoryQuery query);
}
