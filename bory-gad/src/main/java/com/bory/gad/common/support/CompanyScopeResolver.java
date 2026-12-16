package com.bory.gad.common.support;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.service.VendorDataScope;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;

/**
 * GAD 公司数据范围解析。
 *
 * <p>取值优先级：平台数据权限网关（若已接入）→ 配置的单公司口径
 * （与 {@code bory.hrm.company-id} 同源，缺省公司 1）。
 * 请求里的 companyId 只做「收窄」，永远不能扩范围。
 *
 * <p>网关未接入时不退化成「全公司放行」：跨公司写入产生的脏数据无法事后纠错。
 */
@Component
public class CompanyScopeResolver {

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    @Value("${bory.gad.company-id:${bory.hrm.company-id:1}}")
    private Long configuredCompanyId;

    public CompanyScopeResolver(ObjectProvider<DataPermissionGateway> dataPermissionProvider) {
        this.dataPermissionProvider = dataPermissionProvider;
    }

    /** 读取范围：网关缺失时收窄到配置公司。 */
    public CompanyScope readScope(Long operatorId) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway != null) {
            VendorDataScope scope = gateway.getDataScope(operatorId);
            if (scope != null) {
                return scope.isAllCompanies()
                        ? CompanyScope.all()
                        : CompanyScope.of(scope.getAllowedCompanyIds());
            }
        }
        return CompanyScope.of(Collections.singletonList(configuredCompanyId));
    }

    /**
     * 解析某次请求的公司范围。
     *
     * @param explicitCompanyId 前端显式指定的公司，可为空
     */
    public CompanyScope resolve(Long operatorId, Long explicitCompanyId) {
        CompanyScope scope = readScope(operatorId).narrowTo(explicitCompanyId);
        if (scope.isEmpty()) {
            throw new ServiceException("没有可用的公司数据范围");
        }
        return scope;
    }

    /** 写入必须落在范围内，且必须显式指定公司（避免误写默认公司）。 */
    public void assertWritable(Long operatorId, Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        if (!resolve(operatorId, companyId).contains(companyId)) {
            throw new ServiceException("无权在该公司下维护数据");
        }
    }

    public Long defaultCompanyId() {
        return configuredCompanyId;
    }
}
