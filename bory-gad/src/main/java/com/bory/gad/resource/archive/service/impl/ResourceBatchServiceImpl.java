package com.bory.gad.resource.archive.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.dto.ResourceBatchQuery;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.service.IResourceBatchService;
import com.bory.gad.resource.archive.vo.ResourceBatchVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 批量资源批次查询编排（gad_resource_batch）。
 *
 * <p>批次表本身无 company_id，统一通过所属资源主档 gad_resource 的 company_id 做公司隔离。
 */
@Service
public class ResourceBatchServiceImpl implements IResourceBatchService {

    private final ResourceArchiveMapper archiveMapper;

    private final ResourceBatchMapper batchMapper;

    public ResourceBatchServiceImpl(ResourceArchiveMapper archiveMapper, ResourceBatchMapper batchMapper) {
        this.archiveMapper = archiveMapper;
        this.batchMapper = batchMapper;
    }

    @Override
    public IPage<ResourceBatchVO> page(ResourceBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ArchiveSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceBatch> page = new Page<>(pageNum, pageSize);
        List<Long> resourceIds = null;
        if (query.getResourceId() != null) {
            Long resourceId = ValueFormats.requireId(query.getResourceId(), "资源ID");
            ResourceArchive resource = archiveMapper.selectById(resourceId);
            if (resource == null || !companyId.equals(resource.getCompanyId())) {
                throw new ServiceException("资源批次不存在或无权访问");
            }
            resourceIds = new ArrayList<>();
            resourceIds.add(resourceId);
        } else {
            List<ResourceArchive> resources = archiveMapper.selectList(
                    Wrappers.<ResourceArchive>lambdaQuery()
                            .select(ResourceArchive::getId)
                            .eq(ResourceArchive::getCompanyId, companyId));
            if (resources == null || resources.isEmpty()) {
                return new Page<>(pageNum, pageSize, 0);
            }
            resourceIds = resources.stream().map(ResourceArchive::getId).collect(Collectors.toList());
        }
        var wrapper = Wrappers.<ResourceBatch>lambdaQuery()
                .in(ResourceBatch::getResourceId, resourceIds)
                .like(StringUtils.hasText(query.getKeyword()), ResourceBatch::getBatchNo,
                        ArchiveSupport.trimToNull(query.getKeyword()))
                .orderByDesc(ResourceBatch::getCreatedAt)
                .orderByDesc(ResourceBatch::getId);
        IPage<ResourceBatch> source = batchMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceBatchVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceBatchVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ArchiveSupport.requireCompany(companyId);
        Long batchId = ValueFormats.requireId(id, "批次ID");
        ResourceBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("资源批次不存在或无权访问");
        }
        ResourceArchive resource = archiveMapper.selectById(batch.getResourceId());
        if (resource == null || !resolvedCompanyId.equals(resource.getCompanyId())) {
            throw new ServiceException("资源批次不存在或无权访问");
        }
        return toVO(batch);
    }

    private ResourceBatchVO toVO(ResourceBatch batch) {
        ResourceBatchVO vo = new ResourceBatchVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setResourceId(ValueFormats.id(batch.getResourceId()));
        vo.setBatchNo(batch.getBatchNo());
        vo.setTotalQty(ValueFormats.decimal(batch.getTotalQty()));
        vo.setAvailableQty(ValueFormats.decimal(batch.getAvailableQty()));
        vo.setAssignedQty(ValueFormats.decimal(batch.getAssignedQty()));
        vo.setBorrowedQty(ValueFormats.decimal(batch.getBorrowedQty()));
        vo.setMaintenanceQty(ValueFormats.decimal(batch.getMaintenanceQty()));
        vo.setScrappedQty(ValueFormats.decimal(batch.getScrappedQty()));
        vo.setUnitCode(batch.getUnitCode());
        vo.setVersionNo(batch.getVersionNo());
        vo.setCreatedAt(ValueFormats.dateTime(batch.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(batch.getUpdatedAt()));
        return vo;
    }
}
