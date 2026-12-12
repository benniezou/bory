package com.bory.material.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialAttrDef;
import com.bory.material.domain.MaterialAttrValue;
import com.bory.material.mapper.MaterialAttrDefMapper;
import com.bory.material.mapper.MaterialAttrValueMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialAttrService;
import com.bory.system.mapper.SysDictDataMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 物料扩展属性Service业务层处理（Q054 / BORY-12-0127）
 * <p>
 * 背景：material_type 仅 char(2) 四值（1原材料 2半成品 3产成品 4辅料），扩展属性
 * 在主档上无承载模型。本实现落「属性定义 + 取值」两表的最小通用方案：定义端等价于
 * 自定义字段注册（编码/名称/取值类型/字典域），取值端按 (material_id, attr_code)
 * 一行一值 upsert，写侧守卫口径对齐图纸档案与主档守卫惯例：
 * <ul>
 *   <li>定义：attr_code 全局唯一且创建后不可变更；字典型属性必须挂接已配置数据的字典类型；
 *       存在有效取值时禁止删除定义，避免取值悬挂（对齐 8.2-E-01 引用治理教训）。</li>
 *   <li>取值：物料必须存在；定义必须存在且启用；值按定义类型校验（数值/日期/字典值域），
 *       空值提交视为清理该取值；并发撞 uk_mat_attr 时回落为更新。</li>
 * </ul>
 * 读侧不做状态过滤（停用定义的存量取值仍可查），停用只挡新写，留数据治理余地。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Service
public class MaterialAttrServiceImpl implements IMaterialAttrService
{
    /** 取值类型：文本 */
    private static final String TYPE_TEXT = "1";

    /** 取值类型：数值 */
    private static final String TYPE_NUMBER = "2";

    /** 取值类型：日期 */
    private static final String TYPE_DATE = "3";

    /** 取值类型：字典 */
    private static final String TYPE_DICT = "4";

    /** 定义状态：启用 */
    private static final String STATUS_ENABLED = "0";

    /** 取值上限（与 material_attr_value.attr_value varchar(512) 对齐） */
    private static final int MAX_VALUE_LEN = 512;

    /** 严格日期格式：yyyy-MM-dd，禁止 2026-02-31 之类的溢出 */
    private static final DateTimeFormatter STRICT_DATE =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    @Autowired
    private MaterialAttrDefMapper attrDefMapper;

    @Autowired
    private MaterialAttrValueMapper attrValueMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private SysDictDataMapper dictDataMapper;

    @Override
    public List<MaterialAttrDef> selectAttrDefList(MaterialAttrDef query)
    {
        MaterialAttrDef q = query == null ? new MaterialAttrDef() : query;
        return attrDefMapper.selectList(new LambdaQueryWrapper<MaterialAttrDef>()
                .like(StringUtils.isNotEmpty(q.getAttrCode()), MaterialAttrDef::getAttrCode, q.getAttrCode())
                .like(StringUtils.isNotEmpty(q.getAttrName()), MaterialAttrDef::getAttrName, q.getAttrName())
                .eq(StringUtils.isNotEmpty(q.getAttrType()), MaterialAttrDef::getAttrType, q.getAttrType())
                .eq(StringUtils.isNotEmpty(q.getStatus()), MaterialAttrDef::getStatus, q.getStatus())
                .orderByAsc(MaterialAttrDef::getAttrCode));
    }

    @Override
    public MaterialAttrDef selectAttrDefById(Long id)
    {
        return attrDefMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertAttrDef(MaterialAttrDef def)
    {
        if (def == null)
        {
            throw new ServiceException("属性定义不能为空");
        }
        normalizeDef(def);
        validateDefTypeAndDict(def);
        if (countDefByCode(def.getAttrCode(), null) > 0)
        {
            throw new ServiceException("属性编码【" + def.getAttrCode() + "】已存在");
        }
        def.setId(null);
        def.setDelFlag(null);
        if (StringUtils.isEmpty(def.getStatus()))
        {
            def.setStatus(STATUS_ENABLED);
        }
        return attrDefMapper.insert(def);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAttrDef(MaterialAttrDef def)
    {
        if (def == null || def.getId() == null)
        {
            throw new ServiceException("属性定义ID不能为空");
        }
        MaterialAttrDef existing = attrDefMapper.selectById(def.getId());
        if (existing == null)
        {
            throw new ServiceException("属性定义不存在或已删除");
        }
        MaterialAttrDef update = new MaterialAttrDef();
        update.setId(def.getId());
        if (def.getAttrName() != null)
        {
            String name = StringUtils.trim(def.getAttrName());
            if (StringUtils.isEmpty(name))
            {
                throw new ServiceException("属性名称不能为空");
            }
            update.setAttrName(name);
        }
        if (def.getAttrType() != null || def.getDictType() != null)
        {
            // 类型/字典域联动校验：以“提交值优先、缺省回落存量”的有效口径判定
            MaterialAttrDef effective = new MaterialAttrDef();
            effective.setAttrCode(existing.getAttrCode());
            effective.setAttrType(def.getAttrType() != null ? def.getAttrType() : existing.getAttrType());
            effective.setDictType(def.getDictType() != null ? StringUtils.trim(def.getDictType()) : existing.getDictType());
            validateDefTypeAndDict(effective);
            update.setAttrType(effective.getAttrType());
            update.setDictType(effective.getDictType());
        }
        if (def.getStatus() != null)
        {
            update.setStatus(def.getStatus());
        }
        if (def.getRemark() != null)
        {
            update.setRemark(def.getRemark());
        }
        // attr_code 是取值表锚点，创建后不可变更；删除标志不允许回写
        update.setAttrCode(null);
        update.setDelFlag(null);
        return attrDefMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAttrDefByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        List<MaterialAttrDef> defs = attrDefMapper.selectBatchIds(Arrays.asList(ids));
        if (defs.isEmpty())
        {
            return 0;
        }
        List<String> codes = defs.stream().map(MaterialAttrDef::getAttrCode).collect(Collectors.toList());
        Long referenced = attrValueMapper.selectCount(new LambdaQueryWrapper<MaterialAttrValue>()
                .in(MaterialAttrValue::getAttrCode, codes));
        if (referenced != null && referenced > 0)
        {
            throw new ServiceException("属性定义仍存在物料取值，禁止删除，请先清理取值或停用定义");
        }
        return attrDefMapper.deleteByIds(Arrays.asList(ids));
    }

    @Override
    public List<MaterialAttrValue> selectAttrValuesByMaterial(Long materialId)
    {
        if (materialId == null)
        {
            throw new ServiceException("物料ID不能为空");
        }
        List<MaterialAttrValue> values = attrValueMapper.selectList(new LambdaQueryWrapper<MaterialAttrValue>()
                .eq(MaterialAttrValue::getMaterialId, materialId)
                .orderByAsc(MaterialAttrValue::getAttrCode));
        if (values.isEmpty())
        {
            return values;
        }
        // 按定义装配展示元数据（对齐 baseUnitName 的非库字段填充惯例），定义已删则留空不外键悬挂
        List<String> codes = values.stream().map(MaterialAttrValue::getAttrCode).collect(Collectors.toList());
        Map<String, MaterialAttrDef> defMap = attrDefMapper.selectList(new LambdaQueryWrapper<MaterialAttrDef>()
                        .in(MaterialAttrDef::getAttrCode, codes)).stream()
                .collect(Collectors.toMap(MaterialAttrDef::getAttrCode, Function.identity(), (a, b) -> a));
        for (MaterialAttrValue value : values)
        {
            MaterialAttrDef def = defMap.get(value.getAttrCode());
            if (def != null)
            {
                value.setAttrName(def.getAttrName());
                value.setAttrType(def.getAttrType());
                value.setDictType(def.getDictType());
            }
        }
        return values;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int saveAttrValue(MaterialAttrValue value)
    {
        if (value == null || value.getMaterialId() == null || StringUtils.isBlank(value.getAttrCode()))
        {
            throw new ServiceException("物料ID与属性编码不能为空");
        }
        String attrCode = StringUtils.trim(value.getAttrCode());
        Material material = materialMapper.selectById(value.getMaterialId());
        if (material == null)
        {
            throw new ServiceException("物料不存在或已删除，不能维护扩展属性");
        }
        MaterialAttrDef def = selectDefByCode(attrCode);
        if (def == null)
        {
            throw new ServiceException("扩展属性【" + attrCode + "】未定义，请先注册属性定义");
        }
        if (!STATUS_ENABLED.equals(def.getStatus()))
        {
            throw new ServiceException("扩展属性【" + attrCode + "】已停用，不能写入取值");
        }
        String attrValue = StringUtils.trim(value.getAttrValue());
        if (StringUtils.isEmpty(attrValue))
        {
            // 空值提交视为清理，避免调用方先删后插两步操作
            return deleteAttrValue(value.getMaterialId(), attrCode);
        }
        validateValue(def, attrValue);

        MaterialAttrValue existing = attrValueMapper.selectOne(new LambdaQueryWrapper<MaterialAttrValue>()
                .eq(MaterialAttrValue::getMaterialId, value.getMaterialId())
                .eq(MaterialAttrValue::getAttrCode, attrCode)
                .last("limit 1"));
        if (existing != null)
        {
            MaterialAttrValue update = new MaterialAttrValue();
            update.setId(existing.getId());
            update.setAttrValue(attrValue);
            update.setRemark(value.getRemark());
            return attrValueMapper.updateById(update);
        }
        MaterialAttrValue insert = new MaterialAttrValue();
        insert.setMaterialId(value.getMaterialId());
        insert.setAttrCode(attrCode);
        insert.setAttrValue(attrValue);
        insert.setRemark(value.getRemark());
        insert.setDelFlag(null);
        try
        {
            return attrValueMapper.insert(insert);
        }
        catch (DuplicateKeyException e)
        {
            // 并发同键落 uk_mat_attr：重查回落为更新
            MaterialAttrValue raced = attrValueMapper.selectOne(new LambdaQueryWrapper<MaterialAttrValue>()
                    .eq(MaterialAttrValue::getMaterialId, value.getMaterialId())
                    .eq(MaterialAttrValue::getAttrCode, attrCode)
                    .last("limit 1"));
            if (raced == null)
            {
                throw e;
            }
            MaterialAttrValue update = new MaterialAttrValue();
            update.setId(raced.getId());
            update.setAttrValue(attrValue);
            update.setRemark(value.getRemark());
            return attrValueMapper.updateById(update);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAttrValue(Long materialId, String attrCode)
    {
        if (materialId == null || StringUtils.isBlank(attrCode))
        {
            throw new ServiceException("物料ID与属性编码不能为空");
        }
        return attrValueMapper.delete(new LambdaQueryWrapper<MaterialAttrValue>()
                .eq(MaterialAttrValue::getMaterialId, materialId)
                .eq(MaterialAttrValue::getAttrCode, StringUtils.trim(attrCode)));
    }

    /** 查询启用/停用均可的定义（写守卫需要拿到停用态判定） */
    private MaterialAttrDef selectDefByCode(String attrCode)
    {
        return attrDefMapper.selectOne(new LambdaQueryWrapper<MaterialAttrDef>()
                .eq(MaterialAttrDef::getAttrCode, attrCode)
                .last("limit 1"));
    }

    /** 定义入参归一：编码/名称去空格，编码统一大写避免同码异写 */
    private void normalizeDef(MaterialAttrDef def)
    {
        def.setAttrCode(StringUtils.upperCase(StringUtils.trim(def.getAttrCode())));
        def.setAttrName(StringUtils.trim(def.getAttrName()));
        def.setDictType(StringUtils.trimToNull(def.getDictType()));
        if (StringUtils.isEmpty(def.getAttrType()))
        {
            def.setAttrType(TYPE_TEXT);
        }
        if (StringUtils.isEmpty(def.getAttrName()))
        {
            throw new ServiceException("属性名称不能为空");
        }
    }

    /** 类型域校验：合法取值类型；字典型必须挂接已配置数据的字典类型 */
    private void validateDefTypeAndDict(MaterialAttrDef def)
    {
        List<String> types = new ArrayList<>(Arrays.asList(TYPE_TEXT, TYPE_NUMBER, TYPE_DATE, TYPE_DICT));
        if (!types.contains(def.getAttrType()))
        {
            throw new ServiceException("取值类型只能是1（文本）、2（数值）、3（日期）或4（字典）");
        }
        if (TYPE_DICT.equals(def.getAttrType()))
        {
            if (StringUtils.isEmpty(def.getDictType()))
            {
                throw new ServiceException("字典型属性必须指定字典类型");
            }
            Integer configured = dictDataMapper.countDictDataByType(def.getDictType());
            if (configured == null || configured == 0)
            {
                throw new ServiceException("字典类型【" + def.getDictType() + "】不存在或未配置字典数据");
            }
        }
        else
        {
            def.setDictType(null);
        }
    }

    /** 编码唯一性核对，对应 uk_attr_code，excludeId 供后续口径复用 */
    private long countDefByCode(String attrCode, Long excludeId)
    {
        LambdaQueryWrapper<MaterialAttrDef> wrapper = new LambdaQueryWrapper<MaterialAttrDef>()
                .eq(MaterialAttrDef::getAttrCode, attrCode);
        if (excludeId != null)
        {
            wrapper.ne(MaterialAttrDef::getId, excludeId);
        }
        Long count = attrDefMapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    /** 取值按定义类型域校验 */
    private void validateValue(MaterialAttrDef def, String attrValue)
    {
        if (attrValue.length() > MAX_VALUE_LEN)
        {
            throw new ServiceException("属性值长度不能超过" + MAX_VALUE_LEN + "个字符");
        }
        if (TYPE_NUMBER.equals(def.getAttrType()))
        {
            try
            {
                new BigDecimal(attrValue);
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException("扩展属性【" + def.getAttrCode() + "】要求数值，实际值【" + attrValue + "】不合法");
            }
        }
        else if (TYPE_DATE.equals(def.getAttrType()))
        {
            try
            {
                LocalDate.parse(attrValue, STRICT_DATE);
            }
            catch (RuntimeException e)
            {
                throw new ServiceException("扩展属性【" + def.getAttrCode() + "】要求日期（yyyy-MM-dd），实际值【" + attrValue + "】不合法");
            }
        }
        else if (TYPE_DICT.equals(def.getAttrType()))
        {
            boolean matched = dictDataMapper.selectDictDataByType(def.getDictType()).stream()
                    .anyMatch(d -> attrValue.equals(d.getDictValue()));
            if (!matched)
            {
                throw new ServiceException("扩展属性【" + def.getAttrCode() + "】的取值必须是字典【"
                        + def.getDictType() + "】中的字典值");
            }
        }
    }
}
