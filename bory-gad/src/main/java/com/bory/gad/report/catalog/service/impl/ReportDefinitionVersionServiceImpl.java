package com.bory.gad.report.catalog.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.dto.ReportDefinitionVersionQuery;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.catalog.mapper.ReportDefinitionVersionMapper;
import com.bory.gad.report.catalog.service.IReportDefinitionVersionService;
import com.bory.gad.report.catalog.vo.ReportDefinitionVersionVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表版本历史查询（gad_report_definition_version）：仅提供列表与详情，按报表定义所属公司范围隔离。
 */
@Service
public class ReportDefinitionVersionServiceImpl implements IReportDefinitionVersionService {

    private final ReportDefinitionVersionMapper versionMapper;

    private final ReportDefinitionMapper definitionMapper;

    public ReportDefinitionVersionServiceImpl(ReportDefinitionVersionMapper versionMapper,
                                              ReportDefinitionMapper definitionMapper) {
        this.versionMapper = versionMapper;
        this.definitionMapper = definitionMapper;
    }

    @Override
    public IPage<ReportDefinitionVersionVO> page(ReportDefinitionVersionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportCatalogSupport.requireCompany(query.getCompanyId());
        Long reportId = ValueFormats.requireId(query.getReportId(), "报表ID");
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null || (definition.getCompanyId() != null
                && !definition.getCompanyId().equals(companyId))) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (query.getVersionNo() != null && query.getVersionNo() <= 0) {
            throw new ServiceException("版本号必须为正整数");
        }
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        var wrapper = Wrappers.<ReportDefinitionVersion>lambdaQuery()
                .eq(ReportDefinitionVersion::getReportId, reportId)
                .eq(query.getVersionNo() != null, ReportDefinitionVersion::getVersionNo,
                        query.getVersionNo())
                .orderByDesc(ReportDefinitionVersion::getVersionNo)
                .orderByDesc(ReportDefinitionVersion::getId);
        Page<ReportDefinitionVersion> page = new Page<>(pageNum, pageSize);
        IPage<ReportDefinitionVersion> source = versionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportDefinitionVersionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportDefinitionVersion> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportDefinitionVersionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportCatalogSupport.requireCompany(companyId);
        Long versionId = ValueFormats.requireId(id, "版本记录ID");
        ReportDefinitionVersion version = versionMapper.selectById(versionId);
        if (version == null) {
            throw new ServiceException("报表版本记录不存在或无权访问");
        }
        ReportDefinition definition = definitionMapper.selectById(version.getReportId());
        if (definition == null || (definition.getCompanyId() != null
                && !definition.getCompanyId().equals(resolvedCompanyId))) {
            throw new ServiceException("报表版本记录不存在或无权访问");
        }
        return toVO(version);
    }

    private ReportDefinitionVersionVO toVO(ReportDefinitionVersion version) {
        ReportDefinitionVersionVO vo = new ReportDefinitionVersionVO();
        vo.setId(ValueFormats.id(version.getId()));
        vo.setReportId(ValueFormats.id(version.getReportId()));
        vo.setVersionNo(version.getVersionNo());
        vo.setReportConfig(version.getReportConfig());
        vo.setParameterConfig(version.getParameterConfig());
        vo.setDatasetId(ValueFormats.id(version.getDatasetId()));
        vo.setChangeReason(version.getChangeReason());
        vo.setPublishedBy(ValueFormats.id(version.getPublishedBy()));
        vo.setPublishedAt(ReportCatalogSupport.dateTime(version.getPublishedAt()));
        vo.setCreatedBy(ValueFormats.id(version.getCreatedBy()));
        vo.setCreatedAt(ReportCatalogSupport.dateTime(version.getCreatedAt()));
        return vo;
    }
}
