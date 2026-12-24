package com.bory.gad.base.supplier.service;

import com.bory.gad.base.supplier.dto.SupplierContactUpsertRequest;
import com.bory.gad.base.supplier.vo.SupplierContactVO;

import java.util.List;

public interface ISupplierContactService {

    List<SupplierContactVO> list(Long supplierId, boolean plaintext);

    SupplierContactVO detail(Long supplierId, Long contactId, boolean plaintext);

    String create(Long supplierId, SupplierContactUpsertRequest request, String rawKey);

    void update(Long supplierId, Long contactId, SupplierContactUpsertRequest request, String rawKey);

    void delete(Long supplierId, Long contactId, String rawKey);
}
