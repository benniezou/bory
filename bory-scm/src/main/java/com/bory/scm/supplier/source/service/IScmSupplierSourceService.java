package com.bory.scm.supplier.source.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs;

public interface IScmSupplierSourceService
{
    IPage<ScmSupplierSourceVOs.SourceVO> page(Page<ScmSupplierSource> page, ScmSupplierSourceDtos.Query query);

    ScmSupplierSourceVOs.SourceVO detail(Long sourceId);

    ScmSupplierSourceVOs.SourceVO create(ScmSupplierSourceDtos.SaveRequest request, Long operatorId);

    ScmSupplierSourceVOs.SourceVO update(Long sourceId, ScmSupplierSourceDtos.SaveRequest request, Long operatorId);

    List<ScmSupplierSourceVOs.SourceVersionVO> listVersions(Long sourceId);
}
