package com.bory.system.number.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import com.bory.common.utils.StringUtils;

/**
 * 业务编码字段目录
 * <p>
 * 内置通用字段 + 业务模块通过 {@link NumberFieldProvider} 注册的专属字段。
 * 规则发布时校验条件字段、片段字段、流水范围字段必须在本目录内；
 * 取号时只从上下文 Map 取值，不反射 Java 对象、不执行任意表达式。
 *
 * @author bory
 */
@Component
public class NumberFieldCatalog
{
    /** 所有业务通用字段 */
    private static final List<NumberFieldDef> COMMON_FIELDS = List.of(
            new NumberFieldDef("companyCode", "公司代码"),
            new NumberFieldDef("siteCode", "工厂/仓库代码"),
            new NumberFieldDef("deptCode", "部门代码"),
            new NumberFieldDef("categoryCode", "分类代码"),
            new NumberFieldDef("sourceType", "业务来源"));

    /** 内置业务专属字段 */
    private static final Map<String, List<NumberFieldDef>> BUILTIN_FIELDS = new LinkedHashMap<>();

    static
    {
        BUILTIN_FIELDS.put("PURCHASE_ORDER", List.of(new NumberFieldDef("purchaseType", "采购类型")));
        BUILTIN_FIELDS.put("MATERIAL", List.of(new NumberFieldDef("materialCategory", "物料分类")));
        BUILTIN_FIELDS.put("EQUIPMENT", List.of(new NumberFieldDef("equipmentCategory", "设备分类")));
        BUILTIN_FIELDS.put("CUSTOMER", List.of(new NumberFieldDef("customerLevel", "客户等级")));
        BUILTIN_FIELDS.put("SUPPLIER", List.of(new NumberFieldDef("supplierCategory", "供应商分类")));
    }

    /** 业务模块注册的字段：businessType -> (field -> def) */
    private final Map<String, Map<String, NumberFieldDef>> providedFields = new LinkedHashMap<>();

    public NumberFieldCatalog(ObjectProvider<NumberFieldProvider> providers)
    {
        for (NumberFieldProvider provider : providers.orderedStream().toList())
        {
            if (StringUtils.isEmpty(provider.businessType()) || provider.fields() == null)
            {
                continue;
            }
            Map<String, NumberFieldDef> fields = providedFields
                    .computeIfAbsent(provider.businessType(), key -> new LinkedHashMap<>());
            for (NumberFieldDef def : provider.fields())
            {
                fields.put(def.getField(), def);
            }
        }
    }

    /**
     * 某业务类型可用的字段（通用 + 专属）
     */
    public List<NumberFieldDef> listByBusinessType(String businessType)
    {
        List<NumberFieldDef> result = new ArrayList<>(COMMON_FIELDS);
        if (StringUtils.isNotEmpty(businessType))
        {
            result.addAll(BUILTIN_FIELDS.getOrDefault(businessType, Collections.emptyList()));
            Map<String, NumberFieldDef> registered = providedFields.get(businessType);
            if (registered != null)
            {
                result.addAll(registered.values());
            }
        }
        return result;
    }

    /**
     * 字段是否在该业务目录内
     */
    public boolean contains(String businessType, String field)
    {
        if (StringUtils.isEmpty(field))
        {
            return false;
        }
        for (NumberFieldDef def : listByBusinessType(businessType))
        {
            if (def.getField().equals(field))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 已注册字段的全部业务类型（供前端下拉）
     */
    public Set<String> businessTypes()
    {
        Set<String> types = new LinkedHashSet<>(BUILTIN_FIELDS.keySet());
        types.addAll(providedFields.keySet());
        return types;
    }
}
