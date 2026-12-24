package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.mapper.ReportDefinitionVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表版本历史写事务（append-only 版本快照）。
 *
 * <p>历史版本行只增不改不删；仅允许对「当前版本」快照执行写入/刷新（(report_id, version_no) 唯一），
 * 以及在新建版本时追加一条新版本行。不提供删除方法。
 */
@Service
public class ReportDefinitionVersionTxService {

    private static final String VERSION_LABEL = "报表版本历史";

    private final ReportDefinitionVersionMapper versionMapper;

    public ReportDefinitionVersionTxService(ReportDefinitionVersionMapper versionMapper) {
        this.versionMapper = versionMapper;
    }

    /** 发布时写入/刷新当前版本 (report_id, version_no) 的快照，不影响其他历史版本行。 */
    @Transactional(rollbackFor = Exception.class)
    public Long upsertSnapshot(Long reportId, Integer versionNo, String reportConfig,
                               String parameterConfig, Long datasetId, String changeReason,
                               Long publishedBy, LocalDateTime publishedAt, Long operatorId) {
        String config = ReportCatalogSupport.trimToNull(reportConfig);
        if (config == null) {
            config = "{}";
        }
        ReportDefinitionVersion existing = versionMapper.selectOne(
                Wrappers.<ReportDefinitionVersion>lambdaQuery()
                        .eq(ReportDefinitionVersion::getReportId, reportId)
                        .eq(ReportDefinitionVersion::getVersionNo, versionNo));
        if (existing == null) {
            ReportDefinitionVersion version = new ReportDefinitionVersion();
            version.setReportId(reportId);
            version.setVersionNo(versionNo);
            version.setReportConfig(config);
            version.setParameterConfig(parameterConfig);
            version.setDatasetId(datasetId);
            version.setChangeReason(changeReason);
            version.setPublishedBy(publishedBy);
            version.setPublishedAt(publishedAt);
            version.setCreatedBy(operatorId);
            version.setCreatedAt(LocalDateTime.now());
            try {
                versionMapper.insert(version);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("报表定义版本保存冲突，请重试");
            }
            return version.getId();
        }
        int rows = versionMapper.update(null, Wrappers.<ReportDefinitionVersion>lambdaUpdate()
                .set(ReportDefinitionVersion::getReportConfig, config)
                .set(ReportDefinitionVersion::getParameterConfig, parameterConfig)
                .set(ReportDefinitionVersion::getDatasetId, datasetId)
                .set(ReportDefinitionVersion::getChangeReason, changeReason)
                .set(ReportDefinitionVersion::getPublishedBy, publishedBy)
                .set(ReportDefinitionVersion::getPublishedAt, publishedAt)
                .eq(ReportDefinitionVersion::getId, existing.getId())
                .eq(ReportDefinitionVersion::getReportId, reportId)
                .eq(ReportDefinitionVersion::getVersionNo, versionNo));
        OptimisticLockUtils.checkUpdated(rows, VERSION_LABEL);
        return existing.getId();
    }

    /** 新建版本时追加一条版本快照行（历史版本行只增不改）。 */
    @Transactional(rollbackFor = Exception.class)
    public Long insertSnapshot(ReportDefinitionVersion version) {
        try {
            versionMapper.insert(version);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("报表定义版本 " + version.getVersionNo() + " 已存在");
        }
        return version.getId();
    }
}
