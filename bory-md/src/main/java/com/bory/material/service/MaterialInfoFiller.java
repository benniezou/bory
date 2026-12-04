package com.bory.material.service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.bory.common.core.domain.entity.SysDictData;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.system.mapper.SysDictDataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 物料展示信息批量填充器
 * <p>
 * BOM 各表只落物料ID，而页面需要料号/品名/规格/单位名。这里统一按 ID 批量取，
 * 避免列表、详情、树展开逐行回查造成 N+1。
 * 单位名取字典 erp_material_unit：material.base_unit_id 存的是 sys_dict_data.dict_code，
 * 因此按 dict_code 批量查 dict_label，而不是按 dict_value 查。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@Service
public class MaterialInfoFiller
{
    /** 物料单位字典类型 */
    private static final String DICT_MATERIAL_UNIT = "erp_material_unit";

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private SysDictDataMapper dictDataMapper;

    /**
     * 按ID批量取物料，返回 id -> Material；空集合返回空 Map
     */
    public Map<Long, Material> loadMaterials(Collection<Long> ids)
    {
        Set<Long> distinct = distinctIds(ids);
        if (distinct.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<Material> list = materialMapper.selectByIds(distinct);
        if (list == null || list.isEmpty())
        {
            return Collections.emptyMap();
        }
        return list.stream().collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 按 dict_code 批量取单位名称，返回 dictCode -> dictLabel；查不到返回空 Map
     */
    public Map<Long, String> loadUnitNames(Collection<Long> unitIds)
    {
        Set<Long> distinct = distinctIds(unitIds);
        if (distinct.isEmpty())
        {
            return Collections.emptyMap();
        }
        List<SysDictData> list = dictDataMapper.selectBatchIds(distinct);
        if (list == null || list.isEmpty())
        {
            return Collections.emptyMap();
        }
        return list.stream()
                .filter(item -> DICT_MATERIAL_UNIT.equals(item.getDictType()))
                .filter(item -> item.getDictCode() != null && item.getDictLabel() != null)
                .collect(Collectors.toMap(SysDictData::getDictCode, SysDictData::getDictLabel, (a, b) -> a));
    }

    /** 过滤 null 并去重 */
    private Set<Long> distinctIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Collections.emptySet();
        }
        return ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
