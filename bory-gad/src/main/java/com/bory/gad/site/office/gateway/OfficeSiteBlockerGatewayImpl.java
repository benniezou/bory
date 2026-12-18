package com.bory.gad.site.office.gateway;

import com.bory.gad.site.office.vo.OfficeSiteBlockerVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 办公场所业务阻止检查网关实现：汇总全部已注册检查器；无检查器时返回空列表。
 */
@Component
public class OfficeSiteBlockerGatewayImpl implements OfficeSiteBlockerGateway {

    private final ObjectProvider<OfficeSiteBlockerChecker> checkers;

    public OfficeSiteBlockerGatewayImpl(ObjectProvider<OfficeSiteBlockerChecker> checkers) {
        this.checkers = checkers;
    }

    @Override
    public List<OfficeSiteBlockerVO> findBlockers(Long companyId, Long siteId, String actionCode) {
        List<OfficeSiteBlockerVO> result = new ArrayList<OfficeSiteBlockerVO>();
        for (OfficeSiteBlockerChecker checker : checkers) {
            List<OfficeSiteBlockerVO> blockers = checker.findBlockers(companyId, siteId, actionCode);
            if (blockers != null && !blockers.isEmpty()) {
                result.addAll(blockers);
            }
        }
        return result.isEmpty() ? Collections.<OfficeSiteBlockerVO>emptyList() : result;
    }
}
