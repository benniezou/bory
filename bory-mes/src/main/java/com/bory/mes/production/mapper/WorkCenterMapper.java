package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.WorkCenter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 工作中心主档 Mapper（Q089 / BORY-12-0168）。
 * <p>
 * 单表读写走 MyBatis-Plus；跨表事实（编码流水对齐、报工引用计数、按车间批量取
 * 启用产能）写在 WorkCenterMapper.xml。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
@Mapper
public interface WorkCenterMapper extends BaseMapper<WorkCenter>
{
    /**
     * 当前编码前缀下已使用的最大流水（含历史逻辑删除行：逻辑删除不释放唯一键），
     * 用于取号前抬升序列下界（口径同 PRODUCTION_ORDER，BORY-12-0119）。
     */
    Long selectMaxWcSerial(@Param("prefix") String prefix);

    /**
     * 车间下启用状态的工作中心（产能读取用，PMC 排程兜底产能来源）。
     */
    List<WorkCenter> selectEnabledBySiteIds(@Param("siteIds") List<Long> siteIds);

    /**
     * 入参中被有效报工单引用的工作中心ID（删除守卫：被引用即拒删）。
     */
    List<Long> selectReferencedWcIds(@Param("wcIds") List<Long> wcIds);
}
