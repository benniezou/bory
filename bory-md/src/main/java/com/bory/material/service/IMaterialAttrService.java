package com.bory.material.service;

import java.util.List;

import com.bory.material.domain.MaterialAttrDef;
import com.bory.material.domain.MaterialAttrValue;

/**
 * 物料扩展属性Service（Q054 / BORY-12-0127）
 * <p>
 * 承载 material_type 四值之外的业务扩展属性：定义端注册自定义字段
 * （编码/名称/取值类型/字典域），取值端按物料 upsert，写入全程走守卫。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IMaterialAttrService
{
    /** 查询属性定义列表（可按编码/名称模糊、状态过滤） */
    List<MaterialAttrDef> selectAttrDefList(MaterialAttrDef query);

    /** 查询属性定义详情 */
    MaterialAttrDef selectAttrDefById(Long id);

    /** 新增属性定义：编码全局唯一，字典型属性必须挂接已配置的字典类型 */
    int insertAttrDef(MaterialAttrDef def);

    /** 修改属性定义：编码不可变更，可改名称/取值类型/字典类型/状态/备注 */
    int updateAttrDef(MaterialAttrDef def);

    /** 逻辑删除属性定义：仍存在有效取值时禁止删除 */
    int deleteAttrDefByIds(Long[] ids);

    /** 查询某物料的全部扩展属性取值（按定义装配名称/类型） */
    List<MaterialAttrValue> selectAttrValuesByMaterial(Long materialId);

    /** 保存物料扩展属性取值（upsert）：物料存在、定义启用、取值符合类型域才放行 */
    int saveAttrValue(MaterialAttrValue value);

    /** 删除物料某属性取值（逻辑删除） */
    int deleteAttrValue(Long materialId, String attrCode);
}
