package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceCategoryQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRollbackRequest;
import com.bory.gad.resource.category.dto.ResourceCategoryUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceCategoryLifecycleVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVersionVO;

import java.util.List;

/** 办公资源分类配置服务（gad_resource_category / version / lifecycle）。 */
public interface IResourceCategoryService {

    IPage<ResourceCategoryVO> page(ResourceCategoryQuery query);

    ResourceCategoryVO detail(Long companyId, Long id);

    String create(ResourceCategoryUpsertRequest request, String rawKey);

    void update(ResourceCategoryUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ResourceStatusRequest request, String rawKey);

    List<ResourceCategoryVersionVO> versions(Long companyId, Long id);

    List<ResourceCategoryLifecycleVO> lifecycle(Long companyId, Long id);

    void rollback(Long companyId, Long id, ResourceCategoryRollbackRequest request, String rawKey);
}
