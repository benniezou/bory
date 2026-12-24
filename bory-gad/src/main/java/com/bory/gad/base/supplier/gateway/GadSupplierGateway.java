package com.bory.gad.base.supplier.gateway;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import com.bory.gad.base.supplier.domain.Supplier;
import com.bory.gad.base.supplier.domain.SupplierContact;
import com.bory.gad.base.supplier.mapper.GadSupplierContactMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierMapper;
import com.bory.gad.vendor.gateway.SupplierContactSnapshot;
import com.bory.gad.vendor.gateway.SupplierGateway;
import com.bory.gad.vendor.gateway.SupplierSnapshot;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * GAD 内部供应商主数据端口实现：只读取 GAD 自建 gad_supplier / gad_supplier_contact，
 * 解除服务商档案与物品供应商关联对 ERP 供应商模块的依赖。
 */
@Component
public class GadSupplierGateway implements SupplierGateway {

    private final GadSupplierMapper supplierMapper;

    private final GadSupplierContactMapper contactMapper;

    public GadSupplierGateway(GadSupplierMapper supplierMapper, GadSupplierContactMapper contactMapper) {
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
    }

    @Override
    public SupplierSnapshot getSupplier(Long supplierId) {
        if (supplierId == null || supplierId <= 0L) {
            return null;
        }
        Supplier supplier = supplierMapper.selectOne(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getId, supplierId)
                .last("LIMIT 1"));
        if (supplier == null || !SupplierConstants.STATUS_ACTIVE.equals(supplier.getStatus())) {
            return null;
        }
        SupplierSnapshot snapshot = new SupplierSnapshot();
        snapshot.setSupplierId(supplier.getId());
        snapshot.setSupplierCode(supplier.getSupplierCode());
        snapshot.setSupplierName(supplier.getSupplierName());
        snapshot.setTaxNo(StringUtils.hasText(supplier.getTaxpayerId())
                ? supplier.getTaxpayerId() : supplier.getCreditCode());
        snapshot.setActive(true);
        return snapshot;
    }

    @Override
    public SupplierContactSnapshot getContact(Long supplierId, Long contactId) {
        if (supplierId == null || supplierId <= 0L || contactId == null || contactId <= 0L) {
            return null;
        }
        SupplierContact contact = contactMapper.selectOne(Wrappers.<SupplierContact>lambdaQuery()
                .eq(SupplierContact::getId, contactId)
                .eq(SupplierContact::getSupplierId, supplierId)
                .last("LIMIT 1"));
        if (contact == null || !SupplierConstants.STATUS_ACTIVE.equals(contact.getContactStatus())) {
            return null;
        }
        SupplierContactSnapshot snapshot = new SupplierContactSnapshot();
        snapshot.setContactId(contact.getId());
        snapshot.setSupplierId(contact.getSupplierId());
        snapshot.setContactName(contact.getContactName());
        snapshot.setMobile(contact.getMobile());
        snapshot.setActive(true);
        return snapshot;
    }
}
