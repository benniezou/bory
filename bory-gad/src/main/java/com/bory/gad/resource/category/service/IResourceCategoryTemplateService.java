package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceCategoryTemplateVO;

/** 分类与属性模板绑定服务（gad_resource_category_template）。 */
public interface IResourceCategoryTemplateService {

    IPage<ResourceCategoryTemplateVO> page(ResourceCategoryTemplateQuery query);

    ResourceCategoryTemplateVO detail(Long id);

    String create(ResourceCategoryTemplateUpsertRequest request, String rawKey);

    void update(ResourceCategoryTemplateUpsertRequest request, String rawKey);

    void changeStatus(Long id, ResourceStatusRequest request, String rawKey);
}
