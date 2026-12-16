package com.bory.gad.common.support;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 服务端计算出的公司数据范围。
 *
 * <p><b>刻意不可变、无 setter、不放在 dto 包</b>：一旦可被请求体绑定，
 * 前端只要传 {@code {"allCompanies": true}} 就能越权取数。
 */
public final class CompanyScope {

    private final List<Long> allowedCompanyIds;

    private final boolean allCompanies;

    private CompanyScope(List<Long> allowedCompanyIds, boolean allCompanies) {
        this.allowedCompanyIds = allowedCompanyIds;
        this.allCompanies = allCompanies;
    }

    public static CompanyScope all() {
        return new CompanyScope(Collections.<Long>emptyList(), true);
    }

    public static CompanyScope of(Collection<Long> companyIds) {
        if (companyIds == null || companyIds.isEmpty()) {
            return new CompanyScope(Collections.<Long>emptyList(), false);
        }
        List<Long> copy = new ArrayList<Long>();
        for (Long companyId : companyIds) {
            if (companyId != null && !copy.contains(companyId)) {
                copy.add(companyId);
            }
        }
        return new CompanyScope(Collections.unmodifiableList(copy), false);
    }

    public List<Long> getAllowedCompanyIds() {
        return allowedCompanyIds;
    }

    public boolean isAllCompanies() {
        return allCompanies;
    }

    public boolean isEmpty() {
        return !allCompanies && allowedCompanyIds.isEmpty();
    }

    public boolean contains(Long companyId) {
        return allCompanies || (companyId != null && allowedCompanyIds.contains(companyId));
    }

    /** 与请求显式指定的公司取交集；收窄而不是放行。 */
    public CompanyScope narrowTo(Long companyId) {
        if (companyId == null) {
            return this;
        }
        return contains(companyId) ? of(Collections.singletonList(companyId)) : of(Collections.<Long>emptyList());
    }
}
