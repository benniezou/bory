package com.bory.scm.supplier.supply.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialSaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.MaterialUpdateRequest;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.MaterialVO;

public interface IScmSupplierMaterialService
{
    IPage<MaterialVO> pageMaterials(Page<ScmSupplierMaterial> page, MaterialQuery query);

    MaterialVO materialDetail(Long materialId);

    MaterialVO createMaterial(MaterialSaveRequest request, Long operatorId);

    MaterialVO updateMaterial(Long materialId, MaterialUpdateRequest request, Long operatorId);

    MaterialVO activateMaterial(Long materialId, Long operatorId);

    MaterialVO suspendMaterial(Long materialId, Long operatorId);

    MaterialVO terminateMaterial(Long materialId, Long operatorId);
}
