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

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 采购单据展示信息填充器
 * <p>
 * 采购六张表只落物料ID、单位ID、供应商ID，页面需要料号/品名/规格/单位名/供应商名称。
 * 物料与单位统一委托 bory-plm 的 {@link MaterialInfoFiller}（一次批量查询），
 * 供应商同样按去重后的 ID 集合一次批量取主档（IN 查询），列表页不再逐行回查。
 * fill* 只负责「补展示字段」；snapshot* 是写侧快照固化，主档取不到时显式报错拒绝落库
 * （BORY-12-0139 防 NULL 快照绕过），两者都不发起数据库写操作。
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
                fillMaterialSnapshot(item, material);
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
                fillMaterialSnapshot(item, material);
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
                if (StringUtils.isEmpty(receipt.getSupplierCode()))
                {
                    receipt.setSupplierCode(supplier.getSupplierCode());
                }
                if (StringUtils.isEmpty(receipt.getSupplierName()))
                {
                    receipt.setSupplierName(supplier.getSupplierName());
                }
            }
        }
    }

    /**
     * 写单时固化订单供应商快照：始终以主档覆盖入参，客户端伪造无效。
     * <p>
     * BORY-12-0139（8.3-03/0141 口径）防 NULL 快照绕过：主档查不到或主档编码/名称为空时
     * 显式报错拒绝落库，不允许「快照 NULL → MyBatis-Plus 跳过该列 → 校验被绕过后成功建单」。
     * 正常入口已由 {@code PurchaseOrderServiceImpl.assertSupplierPurchasable} 前置拦截，此处为写侧兜底。
     * </p>
     */
    public void snapshotOrder(PurchaseOrder order)
    {
        if (order == null || order.getSupplierId() == null)
        {
            return;
        }
        Supplier supplier = loadSuppliers(Collections.singletonList(order.getSupplierId())).get(order.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException(String.format("供应商（id=%d）不存在或已删除，无法固化供应商快照，禁止落库",
                    order.getSupplierId()));
        }
        order.setSupplierCode(supplier.getSupplierCode());
        order.setSupplierName(supplier.getSupplierName());
        assertSupplierSnapshot(order.getSupplierCode(), order.getSupplierName());
    }

    /**
     * 写单时固化订单行物料快照：始终以主档覆盖入参，客户端伪造无效；
     * 主档查不到时显式报错，防 NULL 快照落库绕过校验（BORY-12-0139）。
     */
    public void snapshotOrderItems(List<PurchaseOrderItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(collect(items, PurchaseOrderItem::getMaterialId));
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseOrderItem item = items.get(i);
            Material material = materials.get(item.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行物料不存在或已删除，无法固化物料快照，禁止落库", i + 1));
            }
            item.setMaterialCode(material.getMaterialCode());
            item.setMaterialName(material.getMaterialName());
            assertMaterialSnapshot(item.getMaterialCode(), item.getMaterialName(), "第 " + (i + 1) + " 行物料");
        }
    }

    /**
     * 收货单供应商快照：优先继承订单快照，缺失时用当前主档兜底；
     * 两个来源都取不到时显式报错，防 NULL 快照收货落库绕过校验（BORY-12-0139）。
     */
    public void snapshotReceipt(PurchaseReceipt receipt, PurchaseOrder order)
    {
        if (receipt == null)
        {
            return;
        }
        if (order != null)
        {
            receipt.setSupplierCode(order.getSupplierCode());
            receipt.setSupplierName(order.getSupplierName());
        }
        if (receipt.getSupplierId() != null
                && (StringUtils.isEmpty(receipt.getSupplierCode()) || StringUtils.isEmpty(receipt.getSupplierName())))
        {
            Supplier supplier = loadSuppliers(Collections.singletonList(receipt.getSupplierId())).get(receipt.getSupplierId());
            if (supplier != null)
            {
                if (StringUtils.isEmpty(receipt.getSupplierCode()))
                {
                    receipt.setSupplierCode(supplier.getSupplierCode());
                }
                if (StringUtils.isEmpty(receipt.getSupplierName()))
                {
                    receipt.setSupplierName(supplier.getSupplierName());
                }
            }
        }
        assertSupplierSnapshot(receipt.getSupplierCode(), receipt.getSupplierName());
    }

    /**
     * 收货明细物料快照：优先继承订单行快照，缺失时用当前物料主档兜底；
     * 两个来源都取不到时显式报错，防 NULL 快照落库绕过校验（BORY-12-0139）。
     */
    public void snapshotReceiptItems(List<PurchaseReceiptItem> items, Map<Long, PurchaseOrderItem> orderItems)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(collect(items, PurchaseReceiptItem::getMaterialId));
        for (int i = 0; i < items.size(); i++)
        {
            PurchaseReceiptItem item = items.get(i);
            PurchaseOrderItem orderItem = orderItems == null || item.getPoItemId() == null
                    ? null : orderItems.get(item.getPoItemId());
            if (orderItem != null)
            {
                item.setMaterialCode(orderItem.getMaterialCode());
                item.setMaterialName(orderItem.getMaterialName());
            }
            Material material = materials.get(item.getMaterialId());
            if (material != null)
            {
                fillMaterialSnapshot(item, material);
            }
            assertMaterialSnapshot(item.getMaterialCode(), item.getMaterialName(), rowLabel(item.getLineNo(), i));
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
        for (Supplier supplier : supplierService.selectSupplierByIds(ids))
        {
            suppliers.put(supplier.getId(), supplier);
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
            if (StringUtils.isEmpty(order.getSupplierCode()))
            {
                order.setSupplierCode(supplier.getSupplierCode());
            }
            if (StringUtils.isEmpty(order.getSupplierName()))
            {
                order.setSupplierName(supplier.getSupplierName());
            }
        }
    }

    /** 只补空快照，不覆盖单据上已固化的历史编码/名称 */
    private void fillMaterialSnapshot(PurchaseOrderItem item, Material material)
    {
        if (StringUtils.isEmpty(item.getMaterialCode()))
        {
            item.setMaterialCode(material.getMaterialCode());
        }
        if (StringUtils.isEmpty(item.getMaterialName()))
        {
            item.setMaterialName(material.getMaterialName());
        }
    }

    /** 只补空快照，不覆盖单据上已固化的历史编码/名称 */
    private void fillMaterialSnapshot(PurchaseReceiptItem item, Material material)
    {
        if (StringUtils.isEmpty(item.getMaterialCode()))
        {
            item.setMaterialCode(material.getMaterialCode());
        }
        if (StringUtils.isEmpty(item.getMaterialName()))
        {
            item.setMaterialName(material.getMaterialName());
        }
    }

    /** 供应商快照写侧兜底：编码/名称任一为空即拒绝落库（BORY-12-0139，防 NULL 快照绕过校验） */
    private void assertSupplierSnapshot(String supplierCode, String supplierName)
    {
        if (StringUtils.isEmpty(supplierCode) || StringUtils.isEmpty(supplierName))
        {
            throw new ServiceException("供应商编码/名称快照无法固化（供应商主档不存在或关键字段为空），禁止落库");
        }
    }

    /** 物料快照写侧兜底：编码/名称任一为空即拒绝落库（BORY-12-0139，防 NULL 快照绕过校验） */
    private void assertMaterialSnapshot(String materialCode, String materialName, String rowLabel)
    {
        if (StringUtils.isEmpty(materialCode) || StringUtils.isEmpty(materialName))
        {
            throw new ServiceException(String.format("%s编码/名称快照无法固化（物料主档不存在或关键字段为空），禁止落库",
                    rowLabel));
        }
    }

    /** 报错定位：有行号用行号，没有按列表序号 */
    private String rowLabel(Integer lineNo, int index)
    {
        return lineNo == null ? "第 " + (index + 1) + " 行" : "行号 " + lineNo;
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
