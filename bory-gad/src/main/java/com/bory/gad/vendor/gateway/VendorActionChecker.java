package com.bory.gad.vendor.gateway;

import com.bory.gad.vendor.service.VendorActionContext;
import com.bory.gad.vendor.vo.VendorActionBlockerVO;

import java.util.List;
import java.util.Set;

/**
 * 状态动作的业务前置检查端口。
 *
 * <p>实现由「掌握那份数据的模块」提供，例如：
 * <ul>
 *   <li>合同模块：关闭前是否还有未终止合同；</li>
 *   <li>工单/费用模块：是否还有未完成业务；</li>
 *   <li>未来若有预约、结算：各模块各自加一个实现。</li>
 * </ul>
 * GAD 只负责汇总并拒绝，不自己判断别的模块的数据。
 *
 * <p><b>必须声明 supportedActions</b>：关闭是高风险动作，
 * 若没有任何检查器声明支持 CLOSE，说明「关闭前检查」根本没接上，
 * 此时必须拒绝关闭（fail-closed），而不能当成「没有阻止项」。
 *
 * <p>检查器抛异常同样视为拒绝：远程不可用时不能默认放行。
 */
public interface VendorActionChecker {

    /**
     * @return 本检查器关心的动作码集合，例如 ["CLOSE"] 或 ["SUSPEND", "CLOSE"]
     */
    Set<String> supportedActions();

    /**
     * @return 阻止原因；返回 null 或空表示放行
     */
    List<VendorActionBlockerVO> check(VendorActionContext context);
}
