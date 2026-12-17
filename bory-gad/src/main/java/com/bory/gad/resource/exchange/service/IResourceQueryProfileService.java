package com.bory.gad.resource.exchange.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileQuery;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileUpsertRequest;
import com.bory.gad.resource.exchange.vo.ResourceQueryProfileVO;

/** 办公资源个人查询方案服务（gad_resource_query_profile）。 */
public interface IResourceQueryProfileService {

    IPage<ResourceQueryProfileVO> page(ResourceQueryProfileQuery query);

    ResourceQueryProfileVO detail(Long companyId, Long id);

    String create(ResourceQueryProfileUpsertRequest request, String rawKey);

    void update(Long id, ResourceQueryProfileUpsertRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    void setDefault(Long companyId, Long id, String rawKey);
}
