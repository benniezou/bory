package com.bory.gad.purchase.support;

import java.util.Locale;

/**
 * 物品判重归一化（GAD-02.1.1 §5.2 冻结口径）。
 *
 * <p>名称与规格各存一份归一值，配合唯一索引做并发兜底（Q4 / IT-E11）。
 * 单位不进判重键（§5.1），因此这里不处理单位字段本身，只处理规格里出现的单位写法。
 */
public final class ItemNormalizer {

    /** §5.2 步骤 4：删除的装饰符号 */
    private static final String DECORATIVE = "（）()【】[]·、,，-—_/";

    private ItemNormalizer() {
    }

    public static String name(String raw) {
        return normalize(raw, false);
    }

    public static String spec(String raw) {
        return normalize(raw, true);
    }

    private static String normalize(String raw, boolean unifyMultiplier) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String s = toHalfWidth(raw.trim().toLowerCase(Locale.ROOT));
        s = s.replaceAll("\\s+", " ");
        if (unifyMultiplier) {
            s = s.replace('*', 'x').replace('×', 'x');
        }
        s = s.replace("毫升", "ml").replace("千克", "kg").replace("克", "g");
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == ' ' || DECORATIVE.indexOf(ch) >= 0) {
                continue;
            }
            out.append(ch);
        }
        return out.toString();
    }

    /** 全角字母数字与常用符号转半角（U+FF01—U+FF5E 与全角空格）。 */
    private static String toHalfWidth(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\u3000') {
                sb.append(' ');
            } else if (ch >= '\uFF01' && ch <= '\uFF5E') {
                sb.append((char) (ch - 0xFEE0));
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
