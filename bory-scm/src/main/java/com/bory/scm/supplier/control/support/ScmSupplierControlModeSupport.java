package com.bory.scm.supplier.control.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlMode;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.system.service.IConfigService;

/**
 * N-226-05/06 管控模式读取与观察日志（G-05a 裁定）：系统配置
 * {@code scm.supplier.control.mode}（OBSERVE|ENFORCE）经既有 ConfigService 缓存读取，
 * 缺失 / 非法 / 读取异常一律降级 OBSERVE，配置异常不得造成供应商业务被全面拦截。
 *
 * <p>调用方统一走 {@link #gate}：守卫自身异常返回 result=null，调用方落回旧闸门，
 * 观察接入不影响业务链路（N-226-02 §4 硬约束）。日志字段固定为
 * 业务入口 + bizType + legacySupplierId + decision + reason + mode，不写供应商名称等敏感列。</p>
 */
@Component
public class ScmSupplierControlModeSupport
{
    private static final Logger log = LoggerFactory.getLogger(ScmSupplierControlModeSupport.class);

    public static final String CONFIG_KEY = "scm.supplier.control.mode";

    private final IConfigService configService;

    public ScmSupplierControlModeSupport(IConfigService configService)
    {
        this.configService = configService;
    }

    /** 每次调用实时读取（ConfigService 自带缓存），支持不发版动态切换 */
    public ScmSupplierControlMode resolveMode()
    {
        String raw;
        try
        {
            raw = configService.selectConfigByKey(CONFIG_KEY);
        }
        catch (RuntimeException e)
        {
            log.error("配置 {} 读取异常，降级 OBSERVE", CONFIG_KEY, e);
            return ScmSupplierControlMode.OBSERVE;
        }
        if (raw == null || raw.trim().isEmpty())
        {
            log.warn("配置 {} 缺失，按默认 OBSERVE 运行", CONFIG_KEY);
            return ScmSupplierControlMode.OBSERVE;
        }
        ScmSupplierControlMode mode = ScmSupplierControlMode.fromRaw(raw);
        if (mode == ScmSupplierControlMode.OBSERVE && !isObserveLiteral(raw))
        {
            log.error("配置 {} 取值非法 [{}]，降级 OBSERVE", CONFIG_KEY, raw);
        }
        return mode;
    }

    /** 执行守卫决策并按模式记观察日志；守卫不可用/异常时 result=null，调用方落回旧闸门 */
    public Gate gate(IScmSupplierControlGuard guard, Long legacySupplierId,
            ScmSupplierControlBizType bizType, String entry)
    {
        ScmSupplierControlMode mode = resolveMode();
        ScmSupplierControlResult result = null;
        if (guard == null)
        {
            log.error("SCM 控制守卫未装配, entry={}, legacySupplierId={}, bizType={}, mode={}",
                    entry, legacySupplierId, bizType, mode);
        }
        else
        {
            try
            {
                result = guard.decide(legacySupplierId, bizType);
            }
            catch (RuntimeException e)
            {
                log.error("SCM 控制守卫决策异常，落回旧闸门, entry={}, legacySupplierId={}, bizType={}, mode={}",
                        entry, legacySupplierId, bizType, mode, e);
            }
        }
        logObservation(entry, bizType, legacySupplierId, mode, result);
        return new Gate(mode, result);
    }

    private void logObservation(String entry, ScmSupplierControlBizType bizType,
            Long legacySupplierId, ScmSupplierControlMode mode, ScmSupplierControlResult result)
    {
        if (result == null)
        {
            return;
        }
        ScmSupplierControlDecision decision = result.decision();
        if (decision == ScmSupplierControlDecision.NOT_BLOCKED
                || decision == ScmSupplierControlDecision.LEGACY_ONLY)
        {
            log.debug("SCM 控制观察, entry={}, bizType={}, legacySupplierId={}, decision={}, reason={}, mode={}",
                    entry, bizType, legacySupplierId, decision, result.reason(), mode);
            return;
        }
        log.warn("SCM 控制观察, entry={}, bizType={}, legacySupplierId={}, decision={}, reason={}, mode={}",
                entry, bizType, legacySupplierId, decision, result.reason(), mode);
    }

    private static boolean isObserveLiteral(String raw)
    {
        return ScmSupplierControlMode.OBSERVE.name().equalsIgnoreCase(raw == null ? "" : raw.trim());
    }

    /** 模式 + 决策快照（result=null 表示守卫不可用，按旧闸门处理，不阻断） */
    public record Gate(ScmSupplierControlMode mode, ScmSupplierControlResult result)
    {
        /** ENFORCE 硬阻断决策 = BLOCKED / MAPPING_MISSING（§4 不得静默放行）；OBSERVE 恒不阻断 */
        public boolean enforceBlocked()
        {
            return mode == ScmSupplierControlMode.ENFORCE
                    && result != null
                    && (result.decision() == ScmSupplierControlDecision.BLOCKED
                            || result.decision() == ScmSupplierControlDecision.MAPPING_MISSING);
        }

        /** ENFORCE 且 SCM 已接管无限制时，允许跳过旧主档启用状态检（存在性检始终保留） */
        public boolean skipLegacyStatus()
        {
            return mode == ScmSupplierControlMode.ENFORCE
                    && result != null
                    && result.decision() == ScmSupplierControlDecision.NOT_BLOCKED;
        }

        /** 拦截原因（面向操作员，来自守卫决策，不含敏感主档内容） */
        public String blockReason()
        {
            return result == null ? "SCM 控制守卫未返回决策" : result.reason();
        }
    }
}
