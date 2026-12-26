package com.bory.material.service;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.port.MaterialRefQueryPort;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link MaterialRefQueryPort} 的 PLM 侧适配。
 *
 * @author bory
 * @date 2026-12-26
 */
@Component
public class MaterialRefQueryPortImpl implements MaterialRefQueryPort
{
    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    @Autowired
    private MaterialBomMapper materialBomMapper;

    @Override
    public Map<Long, MaterialRef> findByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(ids);
        if (materials == null || materials.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, MaterialRef> result = new LinkedHashMap<>();
        for (Material material : materials.values())
        {
            result.putIfAbsent(material.getId(), toRef(material));
        }
        return result;
    }

    @Override
    public MaterialRef findById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return findByIds(List.of(id)).get(id);
    }

    @Override
    public BomRef findBomById(Long bomId)
    {
        if (bomId == null)
        {
            return null;
        }
        MaterialBom bom = materialBomMapper.selectById(bomId);
        if (bom == null)
        {
            return null;
        }
        return new BomRef(bom.getId(), bom.getParentMaterialId(), bom.getBomNo());
    }

    @Override
    public Map<Long, String> findUnitNames(Collection<Long> unitIds)
    {
        if (unitIds == null || unitIds.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, String> names = materialInfoFiller.loadUnitNames(unitIds);
        return names == null ? Collections.emptyMap() : names;
    }

    private static MaterialRef toRef(Material material)
    {
        return new MaterialRef(material.getId(), material.getMaterialCode(), material.getMaterialName(),
                material.getStatus(), material.getSpecModel(), material.getBaseUnitId());
    }
}
