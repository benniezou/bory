package com.bory.gad.vendor.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 服务端计算出的公司数据范围。
 *
 * <p><b>刻意不可变、没有 setter</b>：规格稿把它放在 {@code dto/request} 下，
 * 那个包是给 {@code @RequestBody} 反序列化用的。一旦这个类型可被请求体绑定，
 * 前端只要传 {@code {"allCompanies": true}} 就能拿到全公司数据。
 * 所以这里只有静态工厂，Jackson 无法实例化，也就无法从 HTTP 传入。
 *
 * <p>语义：
 * <ul>
 *   <li>{@link #all()}：平台明确授予全公司权限（RuoYi 的 DATA_SCOPE=ALL）；</li>
 *   <li>{@link #of(Collection)}：只允许列表内的公司；</li>
 *   <li>空列表：没有任何权限，调用方必须拒绝请求，不能退化成「全部」。</li>
 * </ul>
 */
public final class VendorDataScope {

    private final List<Long> allowedCompanyIds;

    private final boolean allCompanies;

    private VendorDataScope(List<Long> allowedCompanyIds, boolean allCompanies) {
        this.allowedCompanyIds = allowedCompanyIds;
        this.allCompanies = allCompanies;
    }

    public static VendorDataScope all() {
        return new VendorDataScope(Collections.<Long>emptyList(), true);
    }

    public static VendorDataScope of(Collection<Long> companyIds) {
        if (companyIds == null) {
            return new VendorDataScope(Collections.<Long>emptyList(), false);
        }
        List<Long> copy = new ArrayList<Long>();
        for (Long companyId : companyIds) {
            if (companyId != null && !copy.contains(companyId)) {
                copy.add(companyId);
            }
        }
        return new VendorDataScope(Collections.unmodifiableList(copy), false);
    }

    public List<Long> getAllowedCompanyIds() {
        return allowedCompanyIds;
    }

    public boolean isAllCompanies() {
        return allCompanies;
    }

    /** 是否空范围（既不是全公司，也没有任何公司）。 */
    public boolean isEmpty() {
        return !allCompanies && allowedCompanyIds.isEmpty();
    }
}
