package com.bory.sop.service;

import java.util.List;

import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;

/**
 * 内容寻址快照服务（§3.1.10）：canonical 序列化 + sha256 + INSERT..ON DUPLICATE KEY id=id 复用。
 */
public interface ISopContentSnapshotService
{
    SopContentSnapshot buildAndPersist(SopMaster master, SopVersion version, List<SopStep> steps,
            List<SopMedia> media, String generatedBy, Long operatorId);

    SopContentSnapshot getById(Long snapshotId);
}
