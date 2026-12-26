package com.bory.eam.mold.service.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.MaterialRefQueryPort;
import com.bory.common.utils.StringUtils;
import com.bory.eam.mold.domain.Mold;
import com.bory.eam.mold.domain.MoldComponent;
import com.bory.eam.mold.domain.dto.MoldComponentDTO;
import com.bory.eam.mold.mapper.MoldComponentMapper;
import com.bory.eam.mold.mapper.MoldMapper;
import com.bory.eam.mold.service.IMoldComponentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 模具组件档案服务实现（design §4.2.3）
 * <p>
 * component_code 模具内唯一：预检排除自身，uk_mold_component 兜底并发；
 * status 只允许 NORMAL/REPLACED/DISABLED；current_life 新增归零、编辑不动。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldComponentServiceImpl implements IMoldComponentService
{
    /** 组件状态（design §4.2.3） */
    private static final Set<String> ALLOWED_STATUS = Set.of("NORMAL", "REPLACED", "DISABLED");

    /** 状态缺省值 */
    private static final String DEFAULT_STATUS = "NORMAL";

    @Autowired
    private MoldMapper moldMapper;

    @Autowired
    private MoldComponentMapper moldComponentMapper;

    @Autowired
    private MaterialRefQueryPort materialRefQueryPort;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long insertComponent(Long moldId, MoldComponentDTO dto, String operator)
    {
        requireMoldForUpdate(moldId);
        String componentCode = dto.getComponentCode().trim();
        String status = normalizeStatus(dto.getStatus());
        requireMaterialIfPresent(dto.getMaterialId());
        requireUniqueCode(moldId, componentCode, null);

        MoldComponent component = new MoldComponent();
        component.setMoldId(moldId);
        component.setComponentCode(componentCode);
        component.setComponentName(dto.getComponentName().trim());
        component.setComponentType(dto.getComponentType());
        component.setMaterialId(dto.getMaterialId());
        component.setSpecification(dto.getSpecification());
        component.setQuantity(dto.getQuantity() == null ? BigDecimal.ONE : dto.getQuantity());
        component.setLifeMethod(dto.getLifeMethod());
        component.setDesignLife(dto.getDesignLife());
        component.setCurrentLife(BigDecimal.ZERO);
        component.setStatus(status);
        component.setRemark(dto.getRemark());
        component.setCreateBy(operator);
        component.setUpdateBy(operator);
        try
        {
            moldComponentMapper.insert(component);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住 uk_mold_component 冲突
            throw new ServiceException("组件编号在该模具内已存在：" + componentCode);
        }
        return component.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateComponent(Long moldId, Long id, MoldComponentDTO dto, String operator)
    {
        requireMoldForUpdate(moldId);
        MoldComponent existing = requireComponent(moldId, id);
        String componentCode = dto.getComponentCode().trim();
        String status = normalizeStatus(dto.getStatus());
        requireMaterialIfPresent(dto.getMaterialId());
        requireUniqueCode(moldId, componentCode, id);

        LambdaUpdateWrapper<MoldComponent> update = new LambdaUpdateWrapper<MoldComponent>()
                .eq(MoldComponent::getId, id)
                .eq(MoldComponent::getMoldId, moldId)
                .set(MoldComponent::getComponentCode, componentCode)
                .set(MoldComponent::getComponentName, dto.getComponentName().trim())
                .set(MoldComponent::getComponentType, dto.getComponentType())
                .set(MoldComponent::getMaterialId, dto.getMaterialId())
                .set(MoldComponent::getSpecification, dto.getSpecification())
                .set(MoldComponent::getQuantity,
                        dto.getQuantity() == null ? existing.getQuantity() : dto.getQuantity())
                .set(MoldComponent::getLifeMethod, dto.getLifeMethod())
                .set(MoldComponent::getDesignLife, dto.getDesignLife())
                .set(MoldComponent::getStatus, status)
                .set(MoldComponent::getRemark, dto.getRemark())
                .set(MoldComponent::getUpdateBy, operator)
                .set(MoldComponent::getGmtModified, new Date());
        try
        {
            if (moldComponentMapper.update(null, update) <= 0)
            {
                throw new ServiceException("组件不存在或已删除：" + id);
            }
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("组件编号在该模具内已存在：" + componentCode);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComponent(Long moldId, Long id)
    {
        int rows = moldComponentMapper.delete(new LambdaQueryWrapper<MoldComponent>()
                .eq(MoldComponent::getMoldId, moldId)
                .eq(MoldComponent::getId, id));
        if (rows <= 0)
        {
            throw new ServiceException("组件不存在或已删除：" + id);
        }
    }

    /** 写前锁模具行：编号唯一预检在锁内串行 */
    private void requireMoldForUpdate(Long moldId)
    {
        Mold mold = moldId == null ? null : moldMapper.selectByIdForUpdate(moldId);
        if (mold == null)
        {
            throw new ServiceException("模具不存在或已删除：" + moldId);
        }
    }

    private MoldComponent requireComponent(Long moldId, Long id)
    {
        MoldComponent component = id == null ? null : moldComponentMapper.selectById(id);
        if (component == null || !Objects.equals(component.getMoldId(), moldId))
        {
            throw new ServiceException("组件不存在或已删除：" + id);
        }
        return component;
    }

    /** 备件物料仅记录（不扣库存），填了才校验存在 */
    private void requireMaterialIfPresent(Long materialId)
    {
        if (materialId != null && materialRefQueryPort.findById(materialId) == null)
        {
            throw new ServiceException("备件物料不存在或已删除：" + materialId);
        }
    }

    private void requireUniqueCode(Long moldId, String componentCode, Long excludeId)
    {
        LambdaQueryWrapper<MoldComponent> wrapper = new LambdaQueryWrapper<MoldComponent>()
                .eq(MoldComponent::getMoldId, moldId)
                .eq(MoldComponent::getComponentCode, componentCode);
        if (excludeId != null)
        {
            wrapper.ne(MoldComponent::getId, excludeId);
        }
        if (moldComponentMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("组件编号在该模具内已存在：" + componentCode);
        }
    }

    private static String normalizeStatus(String status)
    {
        if (StringUtils.isEmpty(status))
        {
            return DEFAULT_STATUS;
        }
        String normalized = status.trim();
        if (!ALLOWED_STATUS.contains(normalized))
        {
            throw new ServiceException("组件状态只能为 NORMAL/REPLACED/DISABLED：" + status);
        }
        return normalized;
    }
}
