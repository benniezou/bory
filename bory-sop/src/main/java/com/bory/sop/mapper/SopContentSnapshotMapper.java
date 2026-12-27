package com.bory.sop.mapper;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sop.domain.SopContentSnapshot;

/**
 * sop_content_snapshot Mapper（内容寻址，规格 §3.1.10）。
 */
public interface SopContentSnapshotMapper extends BaseMapper<SopContentSnapshot>
{
    /**
     * INSERT ... ON DUPLICATE KEY UPDATE id=id：同哈希行复用（规格 §6.1 T1 步骤 5）。
     */
    int insertOnDuplicateKey(SopContentSnapshot snapshot);

    /** 按 content_hash 取快照行 ID（复用既有行时回读）。 */
    Long selectIdByHash(@Param("contentHash") String contentHash);
}
