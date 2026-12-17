package com.bory.gad.resource.archive.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.archive.dto.ResourceBatchQuery;
import com.bory.gad.resource.archive.vo.ResourceBatchVO;

/** 批量资源批次查询服务（gad_resource_batch）。 */
public interface IResourceBatchService {

    IPage<ResourceBatchVO> page(ResourceBatchQuery query);

    ResourceBatchVO detail(Long companyId, Long id);
}
