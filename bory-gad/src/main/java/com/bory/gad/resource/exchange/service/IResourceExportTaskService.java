package com.bory.gad.resource.exchange.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.exchange.dto.ResourceExportCompleteRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportFailRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskQuery;
import com.bory.gad.resource.exchange.vo.ResourceExportTaskVO;

/** 办公资源导出任务服务（gad_resource_export_task）。 */
public interface IResourceExportTaskService {

    IPage<ResourceExportTaskVO> page(ResourceExportTaskQuery query);

    ResourceExportTaskVO detail(Long companyId, Long id);

    String create(ResourceExportTaskCreateRequest request, String rawKey);

    void complete(Long companyId, Long id, ResourceExportCompleteRequest request, String rawKey);

    void fail(Long companyId, Long id, ResourceExportFailRequest request, String rawKey);

    void expire(Long companyId, Long id, String rawKey);
}
