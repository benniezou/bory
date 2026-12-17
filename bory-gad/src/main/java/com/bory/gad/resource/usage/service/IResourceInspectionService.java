package com.bory.gad.resource.usage.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.usage.dto.ResourceInspectionActionRequest;
import com.bory.gad.resource.usage.dto.ResourceInspectionQuery;
import com.bory.gad.resource.usage.dto.ResourceInspectionUpsertRequest;
import com.bory.gad.resource.usage.vo.ResourceInspectionVO;

/**
 * 办公资源检查记录服务。
 */
public interface IResourceInspectionService {

    IPage<ResourceInspectionVO> page(ResourceInspectionQuery query);

    ResourceInspectionVO detail(Long companyId, Long id);

    String create(ResourceInspectionUpsertRequest request, String rawKey);

    void update(Long id, ResourceInspectionUpsertRequest request, String rawKey);

    void cancel(Long companyId, Long id, ResourceInspectionActionRequest request, String rawKey);
}
