package com.bory.common.core.service;

import java.util.List;
import com.bory.common.core.domain.entity.SysDictData;

/**
 * 字典数据读穿透入口：缓存未命中时由实现方回源数据库并重填缓存。
 * bory-system 的字典服务实现此接口，供 common 层工具（Excel 模板/导入/导出）在缓存过期时回源。
 *
 * @author bory
 */
public interface DictDataReadThrough
{
    /**
     * 按字典类型查询字典数据（缓存未命中时回源并重填缓存）
     *
     * @param dictType 字典类型
     * @return 字典数据集合，无数据返回 null
     */
    List<SysDictData> selectDictDataByType(String dictType);
}
