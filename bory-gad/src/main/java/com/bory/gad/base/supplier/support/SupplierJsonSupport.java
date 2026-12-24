package com.bory.gad.base.supplier.support;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 供应商主档 JSON 字段（material_categories）与入参清洗辅助。 */
public final class SupplierJsonSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SupplierJsonSupport() {
    }

    /** 清洗物料类别：去空、去重、限制条数与单条长度；空集合序列化为 null。 */
    public static String normalizeMaterialCategories(List<String> input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String item : input) {
            if (item == null || item.trim().isEmpty()) {
                continue;
            }
            String value = item.trim();
            if (value.length() > SupplierConstants.MATERIAL_CATEGORY_ITEM_MAX_LENGTH) {
                throw new ServiceException("物料类别单项超长，最多 "
                        + SupplierConstants.MATERIAL_CATEGORY_ITEM_MAX_LENGTH + " 字符");
            }
            cleaned.add(value);
            if (cleaned.size() > SupplierConstants.MATERIAL_CATEGORY_MAX_ITEMS) {
                throw new ServiceException("物料类别最多 " + SupplierConstants.MATERIAL_CATEGORY_MAX_ITEMS + " 项");
            }
        }
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(new ArrayList<>(cleaned));
        } catch (JacksonException ex) {
            throw new ServiceException("物料类别序列化失败");
        }
    }

    /** 解析物料类别 JSON 文本，异常或空值返回空列表。 */
    public static List<String> parseMaterialCategories(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            String[] values = MAPPER.readValue(json, String[].class);
            if (values == null || values.length == 0) {
                return Collections.emptyList();
            }
            List<String> result = new ArrayList<>();
            for (String value : values) {
                if (value != null && !value.trim().isEmpty()) {
                    result.add(value.trim());
                }
            }
            return result;
        } catch (JacksonException ex) {
            return Collections.emptyList();
        }
    }
}
