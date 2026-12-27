package com.bory.mes.production.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MesEsopApplicability;

/**
 * ESOP 适用规则 Mapper（行链版本不可变，统一由启动类 @MapperScan 扫描）。
 *
 * @author bory
 * @date 2026-12-28
 */
public interface MesEsopApplicabilityMapper extends BaseMapper<MesEsopApplicability>
{
    /**
     * §8.1 步骤4 候选查询（SQL 预过滤）：ACTIVE + 生效区间左闭右开覆盖 t +
     * 产品维度（EXACT 命中 id 或 ANY）+ 工序维度（EXACT 命中 seq 或 ANY）。
     * 其余十维在引擎内逐条判 MATCH/NO_MATCH/NOT_REQUIRED（§8.5），避免多入口两套规则。
     */
    List<MesEsopApplicability> selectMatchCandidates(@Param("productId") Long productId,
            @Param("operationSeq") Integer operationSeq, @Param("at") LocalDateTime at);

    /**
     * 首日兜底 G02 情况①判定/取材：该产品或该工序历史上配置过（任意状态行）的规则所引用的
     * SOP 集合（distinct sop_id）；空集=一条规则都没配 → 走历史关联兜底或直接 EMPTY。
     */
    List<Long> selectConfiguredSopIds(@Param("productId") Long productId,
            @Param("operationSeq") Integer operationSeq);

    /**
     * 发布前置检查：同 applicability_code 的其它 ACTIVE 行中与 [effectiveTime, expireTime)
     * 区间相交的行（行链区间不重叠不变量，应用层+行锁，MySQL 无区间唯一索引）。
     * excludeId 传本次待发布行 id。
     */
    List<MesEsopApplicability> selectActiveOverlaps(@Param("applicabilityCode") String applicabilityCode,
            @Param("effectiveTime") LocalDateTime effectiveTime, @Param("expireTime") LocalDateTime expireTime,
            @Param("excludeId") Long excludeId);
}
