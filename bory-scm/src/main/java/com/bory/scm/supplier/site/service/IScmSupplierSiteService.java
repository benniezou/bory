package com.bory.scm.supplier.site.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.dto.ScmSupplierSiteDtos;
import com.bory.scm.supplier.site.vo.ScmSupplierSiteVOs;

public interface IScmSupplierSiteService
{
    IPage<ScmSupplierSiteVOs.SiteVO> page(Page<ScmSupplierSite> page, ScmSupplierSiteDtos.Query query);

    ScmSupplierSiteVOs.SiteVO detail(Long siteId);

    ScmSupplierSiteVOs.SiteVO create(ScmSupplierSiteDtos.SaveRequest request, Long operatorId);

    ScmSupplierSiteVOs.SiteVO update(Long siteId, ScmSupplierSiteDtos.SaveRequest request, Long operatorId);

    List<ScmSupplierSiteVOs.SiteVersionVO> listVersions(Long siteId);

    List<ScmSupplierSiteVOs.SiteUsageVO> listUsages(Long siteId, boolean includeHistory);
}
