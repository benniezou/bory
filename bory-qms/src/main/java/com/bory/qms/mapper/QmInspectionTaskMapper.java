package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 质量检验任务 Mapper，对应数据库表 qm_inspection_task
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionTaskMapper extends BaseMapper<QmInspectionTask>
{
    /**
     * 开始检验/发起复检前锁定任务行：串行化同一任务的并发「开始」，防双开执行单。
     * 与 R3-01 采购行锁同一纪律；调用方必须处于事务内（@Transactional）。
     */
    @Select("select * from qm_inspection_task where id = #{id} for update")
    QmInspectionTask selectByIdForUpdate(@Param("id") Long id);
}
