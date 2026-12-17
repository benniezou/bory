package com.bory.gad.resource.exchange.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchQuery;
import com.bory.gad.resource.exchange.dto.ResourceImportCancelRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLinesRequest;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchDetailVO;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchVO;

/** 办公资源导入批次服务（gad_resource_import_batch / line）。 */
public interface IResourceImportBatchService {

    IPage<ResourceImportBatchVO> page(ResourceImportBatchQuery query);

    ResourceImportBatchDetailVO detail(Long companyId, Long id);

    String create(ResourceImportBatchCreateRequest request, String rawKey);

    void replaceLines(Long companyId, Long id, ResourceImportLinesRequest request, String rawKey);

    void precheck(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, ResourceImportCancelRequest request, String rawKey);
}
