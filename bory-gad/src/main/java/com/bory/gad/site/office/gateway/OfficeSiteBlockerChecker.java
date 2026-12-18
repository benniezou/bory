package com.bory.gad.site.office.gateway;

import com.bory.gad.site.office.vo.OfficeSiteBlockerVO;

import java.util.List;

/**
 * 办公场所暂停/关闭的业务阻止检查器扩展点。
 *
 * <p>未来预约、未完成业务等检查方实现该接口并注册为 Spring Bean，
 * 由 {@link OfficeSiteBlockerGatewayImpl} 汇总；当前无检查器时返回空阻止项。
 */
public interface OfficeSiteBlockerChecker {

    List<OfficeSiteBlockerVO> findBlockers(Long companyId, Long siteId, String actionCode);
}
