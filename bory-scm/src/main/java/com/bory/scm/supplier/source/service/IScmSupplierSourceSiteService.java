package com.bory.scm.supplier.source.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs;

public interface IScmSupplierSourceSiteService
{
    IPage<ScmSupplierSourceVOs.SiteVO> page(Page<ScmSupplierSourceSite> page,
            ScmSupplierSourceDtos.SiteQuery query);

    ScmSupplierSourceVOs.SiteVO detail(Long siteId);

    ScmSupplierSourceVOs.SiteVO create(ScmSupplierSourceDtos.SiteSaveRequest request, Long operatorId);

    ScmSupplierSourceVOs.SiteVO update(Long siteId, ScmSupplierSourceDtos.SiteSaveRequest request, Long operatorId);

    List<ScmSupplierSourceVOs.SiteVersionVO> listVersions(Long siteId);
}
