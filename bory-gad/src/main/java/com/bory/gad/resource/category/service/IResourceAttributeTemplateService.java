package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceAttributeTemplateVO;

/** 办公资源属性模板服务（gad_resource_attribute_template）。 */
public interface IResourceAttributeTemplateService {

    IPage<ResourceAttributeTemplateVO> page(ResourceAttributeTemplateQuery query);

    ResourceAttributeTemplateVO detail(Long companyId, Long id);

    String create(ResourceAttributeTemplateUpsertRequest request, String rawKey);

    void update(ResourceAttributeTemplateUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ResourceStatusRequest request, String rawKey);
}
