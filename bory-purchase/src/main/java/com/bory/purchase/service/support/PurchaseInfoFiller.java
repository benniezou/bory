package com.bory.purchase.service.support;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.service.ISupplierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 采购单据展示信息填充器
 * <p>
 * 采购六张表只落物料ID、单位ID、供应商ID，页面需要料号/品名/规格/单位名/供应商名称。
 * 物料与单位统一委托 bory-md 的 {@link MaterialInfoFiller}（一次批量查询），
 * 供应商按 ID 取主档（分页每页去重后通常个位数，逐条取不会形成实质 N+1）。
 * 本类只负责「补展示字段」，不发起任何写操作。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Component
public class PurchaseInfoFiller
{
    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private ISupplierService supplierService;

    /**
     * 填充申请明细：料号/品名/规格/单位名 + 剩余可转量
     */
    public void fillRequisitionItems(List<PurchaseRequisitionItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(collect(items, PurchaseRequisitionItem::getMaterialId));
        Map<Long, String> units = materialInfoFiller.loadUnitNames(collect(items, PurchaseRequisitionItem::getUnitId));
        for (PurchaseRequisitionItem item : items)
        {
            Material material = materials.get(item.getMaterialId());
            if (material != null)
            {
                item.setMaterialCode(material.getMaterialCode());
                item.setMaterialName(material.getMaterialName());
                item.setSpecModel(material.getSpecModel());
            }
            item.setUnitName(units.get(item.getUnitId()));
            item.setRemainQty(remain(item.getApplyQty(), item.getOrderedQty()));
        }
    }

    /**
     * 填充订单明细：料号/品名/规格/单位名 + 剩余可收量
     */
    public void fillOrderItems(List<PurchaseOrderItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(collect(items, PurchaseOrderItem::getMaterialId));
        Map<Long, String> units = materialInfoFiller.loadUnitNames(collect(items, PurchaseOrderItem::getUnitId));
        for (PurchaseOrderItem item : items)
        {
            Material material = materials.get(item.getMaterialId());
            if (material != null)
            {
                item.setMaterialCode(material.getMaterialCode());
                item.setMaterialName(material.getMaterialName());
                item.setSpecModel(material.getSpecModel());
            }
            item.setUnitName(units.get(item.getUnitId()));
            item.setRemainQty(remain(item.getOrderQty(), item.getReceivedQty()));
        }
    }

    /**
     * 填充收货明细：料号/品名/规格/单位名
     */
    public void fillReceiptItems(List<PurchaseReceiptItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(collect(items, PurchaseReceiptItem::getMaterialId));
        Map<Long, String> units = materialInfoFiller.loadUnitNames(collect(items, PurchaseReceiptItem::getUnitId));
        for (PurchaseReceiptItem item : items)
        {
            Material material = materials.get(item.getMaterialId());
            if (material != null)
            {
                item.setMaterialCode(material.getMaterialCode());
                item.setMaterialName(material.getMaterialName());
                item.setSpecModel(material.getSpecModel());
            }
            item.setUnitName(units.get(item.getUnitId()));
        }
    }

    /**
     * 批量填充订单上的供应商编码/名称（列表页用，不再逐行回查）
     */
    public void fillOrders(List<PurchaseOrder> orders)
    {
        if (orders == null || orders.isEmpty())
        {
            return;
        }
        Map<Long, Supplier> suppliers = loadSuppliers(collect(orders, PurchaseOrder::getSupplierId));
        for (PurchaseOrder order : orders)
        {
            applySupplier(order.getSupplierId(), suppliers, order);
        }
    }

    /**
     * 批量填充收货单上的供应商编码/名称（订单号由收货服务另行回填）
     */
    public void fillReceipts(List<PurchaseReceipt> receipts)
    {
        if (receipts == null || receipts.isEmpty())
        {
            return;
        }
        Map<Long, Supplier> suppliers = loadSuppliers(collect(receipts, PurchaseReceipt::getSupplierId));
        for (PurchaseReceipt receipt : receipts)
        {
            Supplier supplier = receipt.getSupplierId() == null ? null : suppliers.get(receipt.getSupplierId());
            if (supplier != null)
            {
                receipt.setSupplierCode(supplier.getSupplierCode());
                receipt.setSupplierName(supplier.getSupplierName());
            }
        }
    }

    /**
     * 按供应商ID批量取主档，返回 id -> Supplier；空集合返回空 Map
     */
    public Map<Long, Supplier> loadSuppliers(Collection<Long> supplierIds)
    {
        Set<Long> ids = distinct(supplierIds);
        if (ids.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, Supplier> suppliers = new HashMap<>(ids.size());
        for (Long id : ids)
        {
            Supplier supplier = supplierService.selectSupplierById(id);
            if (supplier != null)
            {
                suppliers.put(id, supplier);
            }
        }
        return suppliers;
    }

    /** 单个订单的供应商回填（详情页用） */
    public void fillOrder(PurchaseOrder order)
    {
        if (order == null)
        {
            return;
        }
        applySupplier(order.getSupplierId(), loadSuppliers(Collections.singletonList(order.getSupplierId())), order);
    }

    /** 单个收货单的供应商回填（详情页用） */
    public void fillReceipt(PurchaseReceipt receipt)
    {
        if (receipt == null || receipt.getSupplierId() == null)
        {
            return;
        }
        fillReceipts(Collections.singletonList(receipt));
    }

    private void applySupplier(Long supplierId, Map<Long, Supplier> suppliers, PurchaseOrder order)
    {
        Supplier supplier = supplierId == null ? null : suppliers.get(supplierId);
        if (supplier != null)
        {
            order.setSupplierCode(supplier.getSupplierCode());
            order.setSupplierName(supplier.getSupplierName());
        }
    }

    private <T> Set<Long> collect(List<T> rows, java.util.function.Function<T, Long> getter)
    {
        return rows.stream().map(getter).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private Set<Long> distinct(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Collections.emptySet();
        }
        return ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** 剩余数量：不足或缺失一律按 0 处理，页面上不出现负的「剩余可收/可转」 */
    private BigDecimal remain(BigDecimal total, BigDecimal used)
    {
        BigDecimal totalValue = total == null ? BigDecimal.ZERO : total;
        BigDecimal usedValue = used == null ? BigDecimal.ZERO : used;
        BigDecimal remain = totalValue.subtract(usedValue);
        return remain.signum() < 0 ? BigDecimal.ZERO : remain;
    }
}
