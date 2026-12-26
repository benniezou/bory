package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.service.IEamEquipmentService;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.service.IMoldService;
import com.bory.mes.production.domain.OperationResource;
import com.bory.mes.production.mapper.OperationResourceMapper;
import com.bory.mes.production.service.IOperationResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工序资源要求 Service 实现（Q091 / BORY-12-0170）
 * <p>
 * 写侧守卫：resource_type 只接受 EQUIPMENT/MOLD；routing_operation_id 必须命中
 * mes_routing_operation（工艺工序存在性）；资源主档必须存在（EQUIPMENT →
 * md_equipment，MOLD → mold），已报废/已停用即拒配置；编码与名称由服务端按主档
 * 覆盖写入快照，前端传值不作数。同一工序同一资源只允许一条要求（应用层 +
 * 库端唯一键双守卫）。本表为配置事实，删除为物理删。
 * </p>
 *
 * @author bory
 * @date 2026-12-31
 */
@Service
public class OperationResourceServiceImpl implements IOperationResourceService
{
    /** 允许的资源类型（字典 erp_mes_resource_type，本单接线设备/模具两类） */
    private static final Set<String> RESOURCE_TYPES =
            Set.of(OperationResource.TYPE_EQUIPMENT, OperationResource.TYPE_MOLD);

    /** 设备台账状态：已报废（不可逆，拒配置） */
    private static final String EQUIP_SCRAPPED = "SCRAPPED";

    @Autowired
    private OperationResourceMapper operationResourceMapper;

    @Autowired
    private IEamEquipmentService eamEquipmentService;

    @Autowired
    private IMoldService moldService;

    @Override
    public IPage<OperationResource> selectOperationResourcePage(Page<OperationResource> page,
            OperationResource query)
    {
        OperationResource q = query == null ? new OperationResource() : query;
        LambdaQueryWrapper<OperationResource> wrapper = new LambdaQueryWrapper<OperationResource>()
                .eq(q.getRoutingOperationId() != null, OperationResource::getRoutingOperationId,
                        q.getRoutingOperationId())
                .eq(StringUtils.hasText(q.getResourceType()), OperationResource::getResourceType,
                        q.getResourceType())
                .like(StringUtils.hasText(q.getResourceCode()), OperationResource::getResourceCode,
                        q.getResourceCode())
                .like(StringUtils.hasText(q.getResourceName()), OperationResource::getResourceName,
                        q.getResourceName())
                .orderByDesc(OperationResource::getRoutingOperationId)
                .orderByAsc(OperationResource::getResourceType)
                .orderByAsc(OperationResource::getId);
        return operationResourceMapper.selectPage(page, wrapper);
    }

    @Override
    public OperationResource selectOperationResourceById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("工序资源要求ID不能为空");
        }
        return operationResourceMapper.selectById(id);
    }

    @Override
    public List<OperationResource> selectByRoutingOperationIds(List<Long> routingOperationIds)
    {
        if (routingOperationIds == null || routingOperationIds.isEmpty())
        {
            return List.of();
        }
        return operationResourceMapper.selectByRoutingOperationIds(routingOperationIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OperationResource createOperationResource(OperationResource resource, String operator)
    {
        assertShape(resource);
        assertRoutingOperation(resource.getRoutingOperationId());
        assertDuplicate(resource, null);
        applyMasterSnapshot(resource);

        // 主键由服务端预生成（忽略前端入参），与 Q089/Q090 主档口径一致
        resource.setId(IdWorker.getId());
        if (resource.getRequiredFlag() == null)
        {
            resource.setRequiredFlag(1);
        }
        assertRequiredFlag(resource.getRequiredFlag());
        if (resource.getQuantity() == null)
        {
            resource.setQuantity(BigDecimal.ONE);
        }
        resource.setCreateBy(operator);
        resource.setUpdateBy(operator);
        operationResourceMapper.insert(resource);
        return resource;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOperationResource(OperationResource resource, String operator)
    {
        if (resource == null || resource.getId() == null)
        {
            throw new ServiceException("工序资源要求ID不能为空");
        }
        OperationResource exists = operationResourceMapper.selectById(resource.getId());
        if (exists == null)
        {
            throw new ServiceException("工序资源要求不存在或已删除");
        }
        assertShape(resource);
        assertRoutingOperation(resource.getRoutingOperationId());
        assertDuplicate(resource, resource.getId());
        applyMasterSnapshot(resource);
        assertRequiredFlag(resource.getRequiredFlag() == null ? exists.getRequiredFlag()
                : resource.getRequiredFlag());
        if (resource.getRequiredFlag() == null)
        {
            resource.setRequiredFlag(1);
        }
        if (resource.getQuantity() == null)
        {
            resource.setQuantity(exists.getQuantity());
        }
        resource.setCreateBy(null);
        resource.setUpdateBy(operator);
        operationResourceMapper.updateById(resource);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteOperationResourceByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的工序资源要求");
        }
        return operationResourceMapper.deleteBatchIds(Arrays.asList(ids));
    }

    /** 基础形态校验：类型字典、数量非负 */
    private static void assertShape(OperationResource resource)
    {
        if (resource == null || StringUtils.isBlank(resource.getResourceType()))
        {
            throw new ServiceException("资源类型不能为空");
        }
        if (!RESOURCE_TYPES.contains(resource.getResourceType()))
        {
            throw new ServiceException("资源类型只支持 EQUIPMENT（设备）/ MOLD（模具）");
        }
        if (resource.getResourceId() == null)
        {
            throw new ServiceException("资源主档不能为空");
        }
        if (resource.getQuantity() != null && resource.getQuantity().signum() < 0)
        {
            throw new ServiceException("需求数量不能为负数");
        }
    }

    /** 工艺工序存在性守卫（mes_routing_operation 只计数不落对象） */
    private void assertRoutingOperation(Long routingOperationId)
    {
        if (routingOperationId == null)
        {
            throw new ServiceException("工艺工序不能为空");
        }
        if (operationResourceMapper.countRoutingOperation(routingOperationId) <= 0)
        {
            throw new ServiceException("工艺工序不存在或已删除：" + routingOperationId);
        }
    }

    /** 同工序同资源去重守卫（编辑时排除自身） */
    private void assertDuplicate(OperationResource resource, Long excludeId)
    {
        Long duplicated = operationResourceMapper.selectCount(
                new LambdaQueryWrapper<OperationResource>()
                        .eq(OperationResource::getRoutingOperationId, resource.getRoutingOperationId())
                        .eq(OperationResource::getResourceType, resource.getResourceType())
                        .eq(OperationResource::getResourceId, resource.getResourceId())
                        .ne(excludeId != null, OperationResource::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException("该工序已配置此资源要求，请勿重复添加");
        }
    }

    /** 主档存在性校验 + 编码/名称快照覆盖 */
    private void applyMasterSnapshot(OperationResource resource)
    {
        if (OperationResource.TYPE_EQUIPMENT.equals(resource.getResourceType()))
        {
            EamEquipment equipment = eamEquipmentService.selectEamEquipmentById(resource.getResourceId());
            if (equipment == null)
            {
                throw new ServiceException("设备不存在于设备台账（md_equipment）");
            }
            if (EQUIP_SCRAPPED.equalsIgnoreCase(equipment.getStatus()))
            {
                throw new ServiceException("设备【" + equipment.getAssetName() + "】已报废，不能作为工序资源要求");
            }
            resource.setResourceCode(equipment.getEquipCode());
            resource.setResourceName(equipment.getAssetName());
        }
        else
        {
            Mold mold = moldService.selectMoldById(resource.getResourceId());
            if (mold == null)
            {
                throw new ServiceException("模具不存在或已删除");
            }
            if ("SCRAPPED".equalsIgnoreCase(mold.getStatus()))
            {
                throw new ServiceException("模具【" + mold.getMoldName() + "】已报废，不能作为工序资源要求");
            }
            if (mold.getEnabled() != null && mold.getEnabled() != 1)
            {
                throw new ServiceException("模具【" + mold.getMoldName() + "】已停用，不能作为工序资源要求");
            }
            resource.setResourceCode(mold.getMoldCode());
            resource.setResourceName(mold.getMoldName());
        }
    }

    private static void assertRequiredFlag(Integer requiredFlag)
    {
        if (requiredFlag != null && requiredFlag != 0 && requiredFlag != 1)
        {
            throw new ServiceException("是否必需只能为 0（可选）或 1（必需）");
        }
    }
}
