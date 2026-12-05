package com.bory.asset.service.impl;

import com.bory.asset.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionRecordDetail;
import com.bory.asset.mapper.AssetInspectionRecordDetailMapper;
import com.bory.asset.mapper.AssetInspectionRecordMapper;
import com.bory.asset.service.IAssetInspectionRecordService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AssetInspectionRecordServiceImpl implements IAssetInspectionRecordService {

    private final AssetInspectionRecordMapper recordMapper;
    private final AssetInspectionRecordDetailMapper detailMapper;

    public AssetInspectionRecordServiceImpl(AssetInspectionRecordMapper recordMapper,
                                            AssetInspectionRecordDetailMapper detailMapper) {
        this.recordMapper = recordMapper;
        this.detailMapper = detailMapper;
    }

    @Override
    public List<AssetInspectionRecord> listRecords(AssetInspectionRecord query) {
        return recordMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetInspectionRecord> pageRecords(Page<AssetInspectionRecord> page, AssetInspectionRecord query) {
        return recordMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetInspectionRecord> buildQueryWrapper(AssetInspectionRecord query) {
        LambdaQueryWrapper<AssetInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetInspectionRecord::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetInspectionRecord::getFactoryId, query.getFactoryId());
            if (StringUtils.hasText(query.getInspectionNo())) wrapper.like(AssetInspectionRecord::getInspectionNo, query.getInspectionNo().trim());
            if (StringUtils.hasText(query.getBusinessType())) wrapper.eq(AssetInspectionRecord::getBusinessType, query.getBusinessType().trim());
            if (query.getBusinessId() != null) wrapper.eq(AssetInspectionRecord::getBusinessId, query.getBusinessId());
            if (query.getAssetId() != null) wrapper.eq(AssetInspectionRecord::getAssetId, query.getAssetId());
            if (query.getTemplateId() != null) wrapper.eq(AssetInspectionRecord::getTemplateId, query.getTemplateId());
            if (query.getInspectorId() != null) wrapper.eq(AssetInspectionRecord::getInspectorId, query.getInspectorId());
            if (StringUtils.hasText(query.getInspectionStatus())) wrapper.eq(AssetInspectionRecord::getInspectionStatus, query.getInspectionStatus().trim());
            if (StringUtils.hasText(query.getInspectionResult())) wrapper.eq(AssetInspectionRecord::getInspectionResult, query.getInspectionResult().trim());
        }
        wrapper.orderByDesc(AssetInspectionRecord::getInspectionDate).orderByDesc(AssetInspectionRecord::getId);
        return wrapper;
    }

    @Override
    public AssetInspectionRecordBundleDTO getRecordBundle(Long recordId) {
        if (recordId == null) throw new ServiceException("点检记录ID不能为空");
        AssetInspectionRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new ServiceException("点检记录不存在: " + recordId);
        AssetInspectionRecordBundleDTO bundle = new AssetInspectionRecordBundleDTO();
        bundle.setRecord(record);
        bundle.setDetails(listRecordDetails(recordId));
        return bundle;
    }

    @Override
    public List<AssetInspectionRecordDetail> listRecordDetails(Long recordId) {
        if (recordId == null) throw new ServiceException("点检记录ID不能为空");
        LambdaQueryWrapper<AssetInspectionRecordDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionRecordDetail::getRecordId, recordId).orderByAsc(AssetInspectionRecordDetail::getId);
        return detailMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(AssetInspectionRecordBundleDTO dto) {
        if (dto == null || dto.getRecord() == null) throw new ServiceException("点检记录参数不能为空");
        AssetInspectionRecord record = dto.getRecord();
        validateRecordCreate(record);
        checkInspectionNoUnique(record.getInspectionNo().trim(), null);

        if (record.getCompanyId() == null) record.setCompanyId(0L);
        if (record.getFactoryId() == null) record.setFactoryId(0L);
        if (!StringUtils.hasText(record.getPlantCode())) record.setPlantCode("");
        record.setInspectionNo(record.getInspectionNo().trim());
        record.setBusinessType(record.getBusinessType().trim());
        record.setInspectionStatus(record.getInspectionStatus().trim());
        record.setInspectionResult(record.getInspectionResult().trim());
        if (record.getInspectionDate() == null) record.setInspectionDate(LocalDateTime.now());
        if (record.getAbnormalCount() == null) record.setAbnormalCount(0);
        if ("SUBMITTED".equals(record.getInspectionStatus()) && record.getSubmittedAt() == null) {
            record.setSubmittedAt(LocalDateTime.now());
        }
        if (record.getVersion() == null) record.setVersion(0);

        recordMapper.insert(record);
        saveRecordDetails(record, dto.getDetails());
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRecord(AssetInspectionRecordBundleDTO dto) {
        if (dto == null || dto.getRecord() == null || dto.getRecord().getId() == null) {
            throw new ServiceException("更新时点检记录ID不能为空");
        }
        AssetInspectionRecord incoming = dto.getRecord();
        AssetInspectionRecord existing = recordMapper.selectById(incoming.getId());
        if (existing == null) throw new ServiceException("点检记录不存在: " + incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "点检记录");

        if (StringUtils.hasText(incoming.getInspectionNo())) {
            String no = incoming.getInspectionNo().trim();
            checkInspectionNoUnique(no, existing.getId());
            existing.setInspectionNo(no);
        }
        if (StringUtils.hasText(incoming.getBusinessType())) existing.setBusinessType(incoming.getBusinessType().trim());
        if (incoming.getBusinessId() != null) existing.setBusinessId(incoming.getBusinessId());
        existing.setAssetId(incoming.getAssetId());
        if (incoming.getTemplateId() != null) existing.setTemplateId(incoming.getTemplateId());
        if (incoming.getTemplateVersion() != null) existing.setTemplateVersion(incoming.getTemplateVersion());
        if (incoming.getInspectionDate() != null) existing.setInspectionDate(incoming.getInspectionDate());
        if (incoming.getInspectorId() != null) existing.setInspectorId(incoming.getInspectorId());
        if (StringUtils.hasText(incoming.getInspectionStatus())) {
            String status = incoming.getInspectionStatus().trim();
            existing.setInspectionStatus(status);
            if ("SUBMITTED".equals(status) && existing.getSubmittedAt() == null) {
                existing.setSubmittedAt(incoming.getSubmittedAt() != null ? incoming.getSubmittedAt() : LocalDateTime.now());
            }
        }
        if (incoming.getAbnormalCount() != null) existing.setAbnormalCount(incoming.getAbnormalCount());
        if (StringUtils.hasText(incoming.getInspectionResult())) existing.setInspectionResult(incoming.getInspectionResult().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(recordMapper.updateById(existing), "点检记录");

        if (dto.getDetails() != null) {
            LambdaQueryWrapper<AssetInspectionRecordDetail> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(AssetInspectionRecordDetail::getRecordId, existing.getId());
            detailMapper.delete(delWrapper);
            saveRecordDetails(existing, dto.getDetails());
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRecords(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除点检记录ID列表不能为空");
        for (Long recordId : ids) {
            LambdaQueryWrapper<AssetInspectionRecordDetail> detailWrapper = new LambdaQueryWrapper<>();
            detailWrapper.eq(AssetInspectionRecordDetail::getRecordId, recordId);
            detailMapper.delete(detailWrapper);
        }
        return recordMapper.deleteBatchIds(ids) > 0;
    }

    private void saveRecordDetails(AssetInspectionRecord record, List<AssetInspectionRecordDetail> details) {
        if (details == null || details.isEmpty()) return;
        for (AssetInspectionRecordDetail detail : details) {
            if (detail == null || !StringUtils.hasText(detail.getItemName()) || !StringUtils.hasText(detail.getCheckMethod())
                    || !StringUtils.hasText(detail.getResult())) {
                throw new ServiceException("点检明细的项目名称、检查方式、单项结论不能为空");
            }
            detail.setId(null);
            detail.setCompanyId(record.getCompanyId());
            detail.setFactoryId(record.getFactoryId());
            detail.setPlantCode(record.getPlantCode());
            detail.setRecordId(record.getId());
            detail.setItemName(detail.getItemName().trim());
            detail.setCheckMethod(detail.getCheckMethod().trim());
            detail.setResult(detail.getResult().trim());
            if (detail.getVersion() == null) detail.setVersion(0);
            detailMapper.insert(detail);
        }
    }

    private void validateRecordCreate(AssetInspectionRecord record) {
        if (!StringUtils.hasText(record.getInspectionNo())) throw new ServiceException("点检单号不能为空");
        if (!StringUtils.hasText(record.getBusinessType())) throw new ServiceException("业务类型不能为空");
        if (record.getBusinessId() == null) throw new ServiceException("业务扩展表ID不能为空");
        if (record.getTemplateId() == null) throw new ServiceException("模板ID不能为空");
        if (record.getTemplateVersion() == null) throw new ServiceException("模板版本快照不能为空");
        if (record.getInspectorId() == null) throw new ServiceException("点检人ID不能为空");
        if (!StringUtils.hasText(record.getInspectionStatus())) throw new ServiceException("点检单状态不能为空");
        if (!StringUtils.hasText(record.getInspectionResult())) throw new ServiceException("点检结论不能为空");
    }

    private void checkInspectionNoUnique(String inspectionNo, Long excludeId) {
        LambdaQueryWrapper<AssetInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionRecord::getInspectionNo, inspectionNo);
        if (excludeId != null) wrapper.ne(AssetInspectionRecord::getId, excludeId);
        if (recordMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("点检单号已存在: " + inspectionNo);
        }
    }
}
