package com.bory.gad.base.supplier.service;

import com.bory.gad.base.supplier.dto.SupplierBankAccountUpsertRequest;
import com.bory.gad.base.supplier.vo.SupplierBankAccountVO;

import java.util.List;

public interface ISupplierBankAccountService {

    List<SupplierBankAccountVO> list(Long supplierId);

    String create(Long supplierId, SupplierBankAccountUpsertRequest request, String rawKey);

    void update(Long supplierId, Long accountId, SupplierBankAccountUpsertRequest request, String rawKey);

    void delete(Long supplierId, Long accountId, String rawKey);

    void changeDefault(Long supplierId, Long accountId, String rawKey);
}
