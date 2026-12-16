package com.bory.web.controller.gad.supply;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.common.support.CompanyScope;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.purchase.vo.CompanyScopeVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 行政域公司范围接口（GAD 全部页面的 companyId 来源）。
 *
 * <p>不给权限码：它只回登录人自己的可见范围，后端其它接口仍会独立收窄与拒绝，
 * 拿到 ID 不等于拿到数据。
 */
@RestController
@RequestMapping("/gad/supply/company")
public class SupplyCompanyController extends BaseController {

    private final CompanyScopeResolver companyScopeResolver;

    public SupplyCompanyController(CompanyScopeResolver companyScopeResolver) {
        this.companyScopeResolver = companyScopeResolver;
    }

    @GetMapping("/scope")
    public AjaxResult scope() {
        OperatorContext operator = OperatorContext.current();
        CompanyScope scope = companyScopeResolver.readScope(operator.getOperatorId());
        CompanyScopeVO vo = new CompanyScopeVO();
        List<String> ids = new ArrayList<>();
        for (Long id : scope.getAllowedCompanyIds()) {
            ids.add(ValueFormats.id(id));
        }
        vo.setCompanyIds(ids);
        vo.setAllCompanies(scope.isAllCompanies());
        vo.setDefaultCompanyId(ValueFormats.id(scope.isAllCompanies() || ids.isEmpty()
                ? companyScopeResolver.defaultCompanyId()
                : scope.getAllowedCompanyIds().get(0)));
        return AjaxResult.success(vo);
    }
}
