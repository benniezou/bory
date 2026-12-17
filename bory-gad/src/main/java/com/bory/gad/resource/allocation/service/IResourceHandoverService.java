package com.bory.gad.resource.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.allocation.dto.ResourceHandoverActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverQuery;
import com.bory.gad.resource.allocation.dto.ResourceHandoverUpsertRequest;
import com.bory.gad.resource.allocation.vo.ResourceHandoverVO;

/** 办公资源交接单服务（gad_resource_handover / line）。 */
public interface IResourceHandoverService {

    IPage<ResourceHandoverVO> page(ResourceHandoverQuery query);

    ResourceHandoverVO detail(Long companyId, Long id);

    String create(ResourceHandoverUpsertRequest request, String rawKey);

    void update(Long id, ResourceHandoverUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void reject(Long companyId, Long id, ResourceHandoverActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ResourceHandoverActionRequest request, String rawKey);
}
