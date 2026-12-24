package com.bory.gad.base.supplier.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.supplier.dto.SupplierQuery;
import com.bory.gad.base.supplier.dto.SupplierStatusRequest;
import com.bory.gad.base.supplier.dto.SupplierUpsertRequest;
import com.bory.gad.base.supplier.vo.SupplierOptionVO;
import com.bory.gad.base.supplier.vo.SupplierVO;

import java.util.List;

public interface ISupplierService {

    IPage<SupplierVO> page(SupplierQuery query);

    SupplierVO detail(Long id);

    List<SupplierOptionVO> options();

    String create(SupplierUpsertRequest request, String rawKey);

    void update(Long id, SupplierUpsertRequest request, String rawKey);

    void changeStatus(Long id, SupplierStatusRequest request, String rawKey);

    void delete(Long id, String rawKey);
}
