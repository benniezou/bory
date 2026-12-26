package com.bory.material.service;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.port.MaterialRefQueryPort;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link MaterialRefQueryPort} 的 PLM 侧适配（EAM-00-B B5：FMS 资产侧物料快照只读入口）。
 *
 * @author bory
 * @date 2026-12-26
 */
@Component
public class MaterialRefQueryPortImpl implements MaterialRefQueryPort
{
    @Autowired
    private MaterialMapper materialMapper;

    @Override
    public Map<Long, MaterialRef> findByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<Material> materials = materialMapper.selectByIds(ids);
        Map<Long, MaterialRef> result = new LinkedHashMap<>();
        for (Material material : materials)
        {
            result.putIfAbsent(material.getId(),
                    new MaterialRef(material.getId(), material.getMaterialCode(), material.getMaterialName()));
        }
        return result;
    }
}
