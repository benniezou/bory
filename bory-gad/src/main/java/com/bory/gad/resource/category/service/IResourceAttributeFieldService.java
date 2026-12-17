package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceAttributeFieldVO;

/** 办公资源属性字段服务（gad_resource_attribute_field）。 */
public interface IResourceAttributeFieldService {

    IPage<ResourceAttributeFieldVO> page(ResourceAttributeFieldQuery query);

    ResourceAttributeFieldVO detail(Long id);

    String create(ResourceAttributeFieldUpsertRequest request, String rawKey);

    void update(ResourceAttributeFieldUpsertRequest request, String rawKey);

    void changeStatus(Long id, ResourceStatusRequest request, String rawKey);
}
