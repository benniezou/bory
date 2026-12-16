package com.bory.gad.site.office.gateway;

import com.bory.gad.site.office.vo.OfficeSiteBlockerVO;

import java.util.List;

/**
 * 办公场所暂停/关闭前的业务阻止检查端口。
 *
 * <p>未来预约属于 GAD-04、未完成业务属于 GAD-09/其他模块，GAD-01 不能直连它们的 Mapper。
 * 由各业务模块提供公开查询接口，再由本端口汇总成 blockers。
 *
 * <p>本端口没有实现时，暂停/关闭必须失败关闭（fail-closed），不能默认「没有阻止」。
 */
public interface OfficeSiteBlockerGateway {

    /**
     * @param actionCode ACTIVATE / SUSPEND / CLOSE
     * @return 空列表表示可继续；非空表示拒绝并原样返回给前端
     */
    List<OfficeSiteBlockerVO> findBlockers(Long companyId, Long siteId, String actionCode);
}
