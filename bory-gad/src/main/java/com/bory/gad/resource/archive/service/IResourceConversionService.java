package com.bory.gad.resource.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.archive.dto.ResourceConversionActionRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionQuery;
import com.bory.gad.resource.archive.dto.ResourceConversionUpsertRequest;
import com.bory.gad.resource.archive.vo.ResourceConversionVO;

import java.util.List;

/** 资源管理形态转换服务（gad_resource_conversion / gad_resource_conversion_line）。 */
public interface IResourceConversionService {

    IPage<ResourceConversionVO> page(ResourceConversionQuery query);

    ResourceConversionVO detail(Long companyId, Long id);

    String create(ResourceConversionUpsertRequest request, String rawKey);

    void update(ResourceConversionUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, ResourceConversionActionRequest request, String rawKey);

    List<String> complete(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, ResourceConversionActionRequest request, String rawKey);
}
