package com.bory.dataproc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.DispatchRunError;

/**
 * 调度失败行明细Mapper接口
 *
 * <p>只写不读是暂时的：界面按批次查明细的入口还没做(设计 §8 待办)，
 * 现在这张表由 SQL 客户端按 run_log_id 查。</p>
 *
 * @author bory
 */
public interface DispatchRunErrorMapper extends BaseMapper<DispatchRunError>
{
}
