package com.bory.sop.mapper;

import java.util.Date;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sop.domain.SopVersion;

/**
 * sop_version Mapper（全局 @MapperScan 扫描 com.bory.**.mapper，无需 @Mapper）。
 */
public interface SopVersionMapper extends BaseMapper<SopVersion>
{
    /** 主档下最大版本序号（新建版本 version_seq=max+1）。 */
    Integer selectMaxVersionSeq(@Param("sopId") Long sopId);

    /** 悲观锁读版本行（发布事务内重读状态，防并发绕过状态机）。 */
    SopVersion selectForUpdate(@Param("id") Long id);

    /**
     * 不变量 I2 区间求交候选：同 sop 下 SCHEDULED/EFFECTIVE 版本中与新行
     * [effective, expire) 相交者（左闭右开；expire 空=无上限）。空列表=无交。
     */
    List<SopVersion> selectOverlapping(@Param("sopId") Long sopId, @Param("effective") Date effective,
            @Param("expire") Date expire, @Param("excludeVersionId") Long excludeVersionId);

    /** T2：到点应生效的 SCHEDULED 行（effective_time&lt;=now 且区间未过期）。 */
    List<SopVersion> selectDueScheduled(@Param("now") Date now, @Param("limit") int limit);

    /** T2：自然失效的 EFFECTIVE 行（expire_time&lt;=now）。 */
    List<SopVersion> selectNaturalExpired(@Param("now") Date now, @Param("limit") int limit);

    /**
     * T1 步骤 8：同 sop 当前 EFFECTIVE 转 SUPERSEDED（expire 截断到新新生效时刻 + 顶替指针）。
     * 带状态守卫幂等：仅动 EFFECTIVE 行。
     */
    int supersedeOnPublish(@Param("sopId") Long sopId, @Param("newVersionId") Long newVersionId,
            @Param("newEffectiveTime") Date newEffectiveTime);

    /** T2 步骤：SCHEDULED→EFFECTIVE（仅 SCHEDULED 行动，重复执行为空操作）。 */
    int promoteScheduled(@Param("id") Long id, @Param("now") Date now);

    /** T2 步骤：EFFECTIVE 自然失效→SUPERSEDED（仅 EFFECTIVE 行动）。 */
    int markNaturalExpired(@Param("id") Long id, @Param("now") Date now);
}
