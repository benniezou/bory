package com.bory.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mold.domain.MoldFile;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 模具文件 Mapper
 * <p>
 * 只落元数据，物理删除（design §4.1/§4.2.3）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldFileMapper extends BaseMapper<MoldFile>
{
    /**
     * 删除模具时随主档同事务物理清理关联行。
     */
    @Delete("DELETE FROM mold_file WHERE mold_id = #{moldId}")
    int deleteByMoldId(@Param("moldId") Long moldId);
}
