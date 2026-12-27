package com.bory.sop.service.impl;

import java.util.Date;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.mapper.SopContentSnapshotMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.support.SopCanonicalContent;
import com.bory.sop.support.SopConstants;

/**
 * 内容寻址快照服务实现（§3.1.10）：同哈希行复用，审核/发布/版本共用同一行（G2-2 同一份内容不冻结三遍）。
 */
@Service
public class SopContentSnapshotServiceImpl implements ISopContentSnapshotService
{
    @Autowired
    private SopContentSnapshotMapper snapshotMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SopContentSnapshot buildAndPersist(SopMaster master, SopVersion version, List<SopStep> steps,
            List<SopMedia> media, String generatedBy, Long operatorId)
    {
        Map<String, Object> canonical = SopCanonicalContent.build(master, version, steps, media);
        String json = BoryJson.codec().toJson(canonical);
        String hash = SopCanonicalContent.sha256Hex(json);

        SopContentSnapshot existing = snapshotMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<SopContentSnapshot>lambdaQuery()
                        .eq(SopContentSnapshot::getContentHash, hash), false);
        if (existing != null)
        {
            return existing;
        }
        SopContentSnapshot snapshot = new SopContentSnapshot();
        // XML 手工插入路径：雪花 ID/审计列应用层显式写入（惯例 §1：主键应用层赋值、禁库默认时间）
        snapshot.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
        snapshot.setContentHash(hash);
        snapshot.setContent(json);
        snapshot.setSnapshotSchemaVersion(SopConstants.SNAPSHOT_SCHEMA_VERSION);
        snapshot.setByteSize(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        snapshot.setGeneratedBy(generatedBy);
        Date now = new Date();
        String operator = operatorId == null ? "SYSTEM" : String.valueOf(operatorId);
        snapshot.setCreateBy(operator);
        snapshot.setUpdateBy(operator);
        snapshot.setGmtCreate(now);
        snapshot.setGmtModified(now);
        snapshotMapper.insertOnDuplicateKey(snapshot);
        Long id = snapshotMapper.selectIdByHash(hash);
        if (id == null)
        {
            throw new ServiceException("快照写入后按哈希回读失败");
        }
        snapshot.setId(id);
        snapshot.setGmtCreate(now);
        snapshot.setGmtModified(now);
        return snapshot;
    }

    @Override
    public SopContentSnapshot getById(Long snapshotId)
    {
        return snapshotMapper.selectById(snapshotId);
    }
}
