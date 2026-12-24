package com.bory.scm.supplier.delivery.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AsnReviseRequest;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AsnVO;

public interface IScmSupplierAsnService
{
    IPage<AsnVO> pageAsns(Page<ScmSupplierAsn> page, AsnQuery query);

    AsnDetailVO asnDetail(Long asnId);

    AsnDetailVO createAsn(AsnCreateRequest request);

    AsnDetailVO submitAsn(Long asnId);

    AsnDetailVO reviseAsn(Long asnId, AsnReviseRequest request);
}
