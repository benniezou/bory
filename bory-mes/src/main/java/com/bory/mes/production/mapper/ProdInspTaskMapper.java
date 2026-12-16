package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdInspTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 生产巡检任务 Mapper
 * <p>
 * 提交/暂存/取消必须先 selectByIdForUpdate 锁行：MP 未启用乐观锁拦截器，
 * 并发提交靠行锁串行化；排程防重由 schedule_unique_key 唯一索引兜底。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface ProdInspTaskMapper extends BaseMapper<ProdInspTask>
{
    /**
     * 按任务ID锁定行，不存在返回 null。
     */
    ProdInspTask selectByIdForUpdate(@Param("id") Long id);
}
