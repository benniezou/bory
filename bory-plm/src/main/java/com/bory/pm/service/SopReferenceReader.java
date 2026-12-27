package com.bory.pm.service;

/**
 * SOP 权威引用只读端口（pm-spec §2.1 / §8.3 四铁律：跨模块走引用查询服务，禁 Mapper 直连）。
 * <p>
 * bory-sop 模块与 sop_version 表尚未建立（仓库无 bory-sop 目录），本端口为接口位：
 * SOP 批次落地后由 bory-sop 提供真实实现（存在性→状态→落库快照可读字段），
 * bory-plm 不得 import 不存在的包。悬空不修：引用缺失/暂不可校验时按「关联异常」
 * 登记展示，不自动修复、不阻断绑定动作（PM-69 Q118 CrossModuleRefGuard 范式 / 69D D09）。
 *
 * @author bory
 * @date 2026-12-27
 */
public interface SopReferenceReader
{
    /**
     * 检查 SOP（版本）引用是否有效。
     *
     * @param sopId        SOP 主档ID
     * @param sopVersionId 锁定的版本行ID，可为 null（冻结前未锁版）
     * @return 校验结论，缺省实现返回 {@link Result#UNKNOWN}（暂不可校验）
     */
    Result inspect(Long sopId, Long sopVersionId);

    /** 引用校验结论三态 */
    enum Result
    {
        /** 引用对象存在且有效 */
        OK,
        /** 引用对象缺失/已废止——登记悬空=关联异常，不阻断（悬空不修） */
        MISSING,
        /** 当前环境暂不可校验（bory-sop 未落地等缺省态）——按悬空登记处理，不阻断 */
        UNKNOWN
    }
}
