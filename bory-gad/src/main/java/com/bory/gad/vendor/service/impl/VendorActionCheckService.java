package com.bory.gad.vendor.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.gateway.VendorActionChecker;
import com.bory.gad.vendor.service.VendorActionContext;
import com.bory.gad.vendor.vo.VendorActionBlockerVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 汇总所有业务检查器的阻止原因。
 *
 * <p>三条规则，缺一条都会把「检查」变成摆设：
 * <ol>
 *   <li><b>只问关心这个动作的检查器</b>：合同检查器不该对「启用」发表意见；</li>
 *   <li><b>关闭必须有人管</b>：没有任何检查器声明支持 CLOSE 时拒绝关闭。
 *       否则「关闭前检查合同」这句话在代码里等于不存在，而接口却显示成功；</li>
 *   <li><b>检查器异常一律拒绝</b>：远程模块超时不能解释成「没有阻止项」。</li>
 * </ol>
 *
 * <p>注意：这里只做「查询 + 汇总」，不提供任何锁。检查与真正更新之间仍存在时间差，
 * 关闭这类动作的最终保障必须由业务方提供版本/锁定机制（见落地说明 §风险）。
 */
@Service
public class VendorActionCheckService {

    private final List<VendorActionChecker> checkers;

    public VendorActionCheckService(List<VendorActionChecker> checkers) {
        this.checkers = checkers == null
                ? Collections.<VendorActionChecker>emptyList() : checkers;
    }

    public List<VendorActionBlockerVO> check(VendorActionContext context) {
        String actionCode = context.getActionCode();
        List<VendorActionBlockerVO> blockers =
                new ArrayList<VendorActionBlockerVO>();
        int supporting = 0;

        for (VendorActionChecker checker : checkers) {
            if (!supports(checker, actionCode)) {
                continue;
            }
            supporting++;
            List<VendorActionBlockerVO> found;
            try {
                found = checker.check(context);
            } catch (ServiceException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                throw new ServiceException("动作前置检查暂不可用（"
                        + checker.getClass().getSimpleName() + "），已拒绝本次操作：" + ex.getMessage());
            }
            if (found != null && !found.isEmpty()) {
                blockers.addAll(found);
            }
        }

        if (supporting == 0 && isHighRisk(actionCode)) {
            throw new ServiceException("关闭前的合同与未完成业务检查尚未接入，暂不允许关闭服务商档案");
        }
        return blockers;
    }

    /** 当前是否有检查器声明支持该动作（供详情页判断「关闭按钮是否可信」）。 */
    public boolean hasCheckerFor(String actionCode) {
        for (VendorActionChecker checker : checkers) {
            if (supports(checker, actionCode)) {
                return true;
            }
        }
        return false;
    }

    private boolean supports(VendorActionChecker checker, String actionCode) {
        Set<String> supported = checker.supportedActions();
        return supported != null && supported.contains(actionCode);
    }

    /**
     * 高风险动作 = 关闭。
     *
     * <p>暂停暂不列入：暂停的合同规则尚未冻结（SP-D03），
     * 现在强制要求「暂停检查器」只会逼出一个永远返回空列表的假实现。
     */
    private boolean isHighRisk(String actionCode) {
        return VendorConstants.ACTION_CLOSE.equals(actionCode);
    }
}
