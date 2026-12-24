package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceCategoryAttributeVO;

/** 分类专属属性配置服务（gad_resource_category_attribute）。 */
public interface IResourceCategoryAttributeService {

    IPage<ResourceCategoryAttributeVO> page(ResourceCategoryAttributeQuery query);

    ResourceCategoryAttributeVO detail(Long id);

    String create(ResourceCategoryAttributeUpsertRequest request, String rawKey);

    void update(ResourceCategoryAttributeUpsertRequest request, String rawKey);

    void changeStatus(Long id, ResourceStatusRequest request, String rawKey);
}
