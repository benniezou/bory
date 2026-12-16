package com.bory.gad.vendor.service;

import com.bory.gad.vendor.domain.VendorCategory;

/**
 * 分类操作历史的 JSON 快照（白名单，不序列化整个实体）。
 *
 * <p>为什么手写而不是用 ObjectMapper：仓库里 `com.bory.common.*` 的源码不在工程内，
 * 无法确认是否暴露了可复用的 JSON 工具；引入一个新的 JSON 依赖只为了写 9 个字段，
 * 会让「本模块能不能编译」多一个未知前提。这里只支持字符串/数字，60 行足够。
 *
 * <p>为什么必须白名单：直接 `toString()` 或反射全字段，会把 del_flag、生成列、
 * 以及将来新增的敏感字段一并写进审计表。审计表一旦写入就无法修改。
 *
 * <p>同时刻意**不写** description：它是自由文本，可能是长篇内部备注；
 * 快照要能回答「改了哪个字段、从什么改成什么」，不需要复制整段说明。
 */
public final class VendorCategorySnapshot {

    private VendorCategorySnapshot() {
    }

    /**
     * @return 合法 JSON 对象字符串；入参为 null 时返回 null（历史列允许 NULL）
     */
    public static String of(VendorCategory category) {
        if (category == null) {
            return null;
        }
        StringBuilder json = new StringBuilder(160);
        json.append('{');
        appendString(json, "id", category.getId() == null ? null : String.valueOf(category.getId()));
        appendString(json, "scope", category.getCompanyId() == null ? "GROUP" : "COMPANY");
        appendString(json, "companyId",
                category.getCompanyId() == null ? null : String.valueOf(category.getCompanyId()));
        appendString(json, "categoryCode", category.getCategoryCode());
        appendString(json, "categoryName", category.getCategoryName());
        appendString(json, "parentId",
                category.getParentId() == null ? null : String.valueOf(category.getParentId()));
        appendString(json, "categoryPath", category.getCategoryPath());
        appendNumber(json, "categoryLevel", category.getCategoryLevel());
        appendNumber(json, "sortOrder", category.getSortOrder());
        appendNumber(json, "enabled", category.getEnabled());
        json.append('}');
        return json.toString();
    }

    /** 只改路径/层级的移动场景：after 快照由内存对象给出，不必回查数据库。 */
    public static String ofMoved(VendorCategory category, String newPath, int newLevel) {
        if (category == null) {
            return null;
        }
        VendorCategory copy = new VendorCategory();
        copy.setId(category.getId());
        copy.setCompanyId(category.getCompanyId());
        copy.setCategoryCode(category.getCategoryCode());
        copy.setCategoryName(category.getCategoryName());
        copy.setParentId(category.getParentId());
        copy.setCategoryPath(newPath);
        copy.setCategoryLevel(newLevel);
        copy.setSortOrder(category.getSortOrder());
        copy.setEnabled(category.getEnabled());
        return of(copy);
    }

    private static void appendString(StringBuilder json, String name, String value) {
        openField(json, name);
        if (value == null) {
            json.append("null");
            return;
        }
        json.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"':
                    json.append("\\\"");
                    break;
                case '\\':
                    json.append("\\\\");
                    break;
                case '\n':
                    json.append("\\n");
                    break;
                case '\r':
                    json.append("\\r");
                    break;
                case '\t':
                    json.append("\\t");
                    break;
                default:
                    if (ch < 0x20) {
                        json.append(String.format("\\u%04x", (int) ch));
                    } else {
                        json.append(ch);
                    }
            }
        }
        json.append('"');
    }

    private static void appendNumber(StringBuilder json, String name, Integer value) {
        openField(json, name);
        json.append(value == null ? "null" : value.toString());
    }

    private static void openField(StringBuilder json, String name) {
        if (json.charAt(json.length() - 1) != '{') {
            json.append(',');
        }
        json.append('"').append(name).append("\":");
    }
}
