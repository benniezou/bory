package com.bory.outsource.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOutsideWarehouse;
import com.bory.outsource.domain.dto.OsOutsideWarehouseSaveDTO;
import com.bory.outsource.domain.support.OutsourceOrderRules;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOutsideWarehouseMapper;
import com.bory.outsource.service.IOutsourceWarehouseService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.Set;

/**
 * 外协仓映射服务实现。
 * <p>唯一性由 uk_os_outside_supplier / uk_os_outside_warehouse 兜底，写入前预检给出可读错误；
 * 停用或更换绑定前校验该供应商无在途订单，防止订单引用的外协仓在履约中途失效。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class OutsourceWarehouseServiceImpl implements IOutsourceWarehouseService
{
    private static final String SITE_WAREHOUSE = "WAREHOUSE";

    private static final String STATUS_ENABLED = "ENABLED";

    private static final String STATUS_DISABLED = "DISABLED";

    private static final Set<String> STATUSES = Set.of(STATUS_ENABLED, STATUS_DISABLED);

    @Autowired
    private OsOutsideWarehouseMapper warehouseMapper;

    @Autowired
    private OsOrderMapper orderMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private ISupplierService supplierService;

    @Autowired
    private IScmSupplierControlGuard supplierControlGuard;

    @Autowired
    private ScmSupplierControlModeSupport controlModeSupport;

    @Override
    public IPage<OsOutsideWarehouse> selectWarehousePage(Page<OsOutsideWarehouse> page,
            OsOutsideWarehouse query)
    {
        LambdaQueryWrapper<OsOutsideWarehouse> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            wrapper.eq(query.getSupplierId() != null, OsOutsideWarehouse::getSupplierId, query.getSupplierId());
            wrapper.eq(query.getWarehouseSiteId() != null, OsOutsideWarehouse::getWarehouseSiteId,
                    query.getWarehouseSiteId());
            wrapper.eq(StringUtils.hasText(query.getStatus()), OsOutsideWarehouse::getStatus, query.getStatus());
            wrapper.like(StringUtils.hasText(query.getWarehouseName()), OsOutsideWarehouse::getWarehouseName,
                    query.getWarehouseName());
        }
        wrapper.orderByAsc(OsOutsideWarehouse::getId);
        return warehouseMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveWarehouse(OsOutsideWarehouseSaveDTO dto, String operator)
    {
        Supplier supplier = requireSupplier(dto.getSupplierId());
        Site site = requireWarehouseSite(dto.getWarehouseSiteId(), true);
        String status = normalizeStatus(dto.getStatus(), STATUS_ENABLED);
        assertUnique(dto.getSupplierId(), dto.getWarehouseSiteId(), null);

        OsOutsideWarehouse entity = new OsOutsideWarehouse();
        entity.setSupplierId(dto.getSupplierId());
        entity.setSupplierName(supplier.getSupplierName());
        entity.setWarehouseSiteId(dto.getWarehouseSiteId());
        entity.setWarehouseName(site.getSiteName());
        entity.setStatus(status);
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(operator);
        try
        {
            warehouseMapper.insert(entity);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("OS_WAREHOUSE_ALREADY_MAPPED: 供应商或外协仓地点已被占用");
        }
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWarehouse(Long id, OsOutsideWarehouseSaveDTO dto, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("OS_WAREHOUSE_ID_REQUIRED: 外协仓映射ID不能为空");
        }
        OsOutsideWarehouse existing = warehouseMapper.selectById(id);
        if (existing == null)
        {
            throw new ServiceException("OS_WAREHOUSE_NOT_FOUND: 外协仓映射不存在或已删除");
        }
        // 停用或更换绑定都会让在途订单引用的外协仓失效，统一按旧绑定做在途校验；
        // 站点启用校验只在新建/换绑时生效：站点事后被停用时，既有映射仍必须允许停用或改备注
        boolean bindingChanged = !Objects.equals(dto.getSupplierId(), existing.getSupplierId())
                || !Objects.equals(dto.getWarehouseSiteId(), existing.getWarehouseSiteId());
        Supplier supplier = requireSupplier(dto.getSupplierId());
        Site site = requireWarehouseSite(dto.getWarehouseSiteId(), bindingChanged);
        // 更新时空 status 沿用旧值，避免“只改备注”把已停用映射静默恢复启用
        String status = normalizeStatus(dto.getStatus(),
                StringUtils.hasText(existing.getStatus()) ? existing.getStatus() : STATUS_ENABLED);
        assertUnique(dto.getSupplierId(), dto.getWarehouseSiteId(), id);

        boolean disabling = STATUS_DISABLED.equals(status) && !STATUS_DISABLED.equals(existing.getStatus());
        if (bindingChanged || disabling)
        {
            assertNoInTransitOrder(existing.getSupplierId(), existing.getWarehouseSiteId());
        }

        OsOutsideWarehouse update = new OsOutsideWarehouse();
        update.setId(id);
        update.setSupplierId(dto.getSupplierId());
        update.setSupplierName(supplier.getSupplierName());
        update.setWarehouseSiteId(dto.getWarehouseSiteId());
        update.setWarehouseName(site.getSiteName());
        update.setStatus(status);
        // updateById 的 NOT_NULL 策略会让 null 跳过 SET，显式置空串才能清空备注
        update.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        update.setUpdateBy(operator);
        try
        {
            warehouseMapper.updateById(update);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("OS_WAREHOUSE_ALREADY_MAPPED: 供应商或外协仓地点已被占用");
        }
    }

    private Supplier requireSupplier(Long supplierId)
    {
        Supplier supplier = supplierId == null ? null : supplierService.selectSupplierById(supplierId);
        if (supplier == null)
        {
            throw new ServiceException("OS_WAREHOUSE_SUPPLIER_NOT_FOUND: 供应商不存在或已删除");
        }
        ScmSupplierControlModeSupport.Gate controlGate = controlModeSupport.gate(
                supplierControlGuard, supplierId, ScmSupplierControlBizType.OUTSOURCE, "outsource_warehouse_save");
        if (controlGate.enforceBlocked())
        {
            throw new ServiceException("SCM 管控拦截：" + controlGate.blockReason());
        }
        return supplier;
    }

    private Site requireWarehouseSite(Long warehouseSiteId, boolean requireEnabled)
    {
        Site site = warehouseSiteId == null ? null : siteMapper.selectById(warehouseSiteId);
        if (site == null)
        {
            throw new ServiceException("OS_WAREHOUSE_SITE_NOT_FOUND: 外协仓地点不存在或已删除");
        }
        if (!SITE_WAREHOUSE.equals(site.getPrimaryUsage()))
        {
            throw new ServiceException("OS_WAREHOUSE_SITE_USAGE_INVALID: 外协仓地点用途必须是 WAREHOUSE");
        }
        if (requireEnabled && STATUS_DISABLED.equals(site.getStatus()))
        {
            throw new ServiceException("OS_WAREHOUSE_SITE_DISABLED: 外协仓地点已停用");
        }
        return site;
    }

    private String normalizeStatus(String status, String fallback)
    {
        if (!StringUtils.hasText(status))
        {
            return fallback;
        }
        String normalized = status.trim().toUpperCase();
        if (!STATUSES.contains(normalized))
        {
            throw new ServiceException("OS_WAREHOUSE_STATUS_INVALID: 状态仅支持 ENABLED/DISABLED");
        }
        return normalized;
    }

    private void assertUnique(Long supplierId, Long warehouseSiteId, Long excludeId)
    {
        Long supplierCount = warehouseMapper.selectCount(new LambdaQueryWrapper<OsOutsideWarehouse>()
                .eq(OsOutsideWarehouse::getSupplierId, supplierId)
                .ne(excludeId != null, OsOutsideWarehouse::getId, excludeId));
        if (supplierCount != null && supplierCount > 0)
        {
            throw new ServiceException("OS_WAREHOUSE_SUPPLIER_MAPPED: 该供应商已绑定外协仓");
        }
        Long siteCount = warehouseMapper.selectCount(new LambdaQueryWrapper<OsOutsideWarehouse>()
                .eq(OsOutsideWarehouse::getWarehouseSiteId, warehouseSiteId)
                .ne(excludeId != null, OsOutsideWarehouse::getId, excludeId));
        if (siteCount != null && siteCount > 0)
        {
            throw new ServiceException("OS_WAREHOUSE_SITE_MAPPED: 该外协仓地点已被其他供应商绑定");
        }
    }

    private void assertNoInTransitOrder(Long supplierId, Long warehouseSiteId)
    {
        Long count = orderMapper.selectCount(new LambdaQueryWrapper<OsOrder>()
                .eq(OsOrder::getSupplierId, supplierId)
                .eq(OsOrder::getOutWarehouseId, warehouseSiteId)
                .in(OsOrder::getOrderStatus, OutsourceOrderRules.STATUS_APPROVED,
                        OutsourceOrderRules.STATUS_IN_PROGRESS));
        if (count != null && count > 0)
        {
            throw new ServiceException("OS_WAREHOUSE_IN_TRANSIT: 该供应商存在在途订单，不允许停用或更换外协仓绑定");
        }
    }
}
