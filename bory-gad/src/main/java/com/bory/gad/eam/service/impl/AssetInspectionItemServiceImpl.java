package com.bory.gad.eam.service.impl;

import com.bory.gad.eam.domain.AssetInspectionItem;
import com.bory.gad.eam.mapper.AssetInspectionItemMapper;
import com.bory.gad.eam.service.IAssetInspectionItemService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class AssetInspectionItemServiceImpl implements IAssetInspectionItemService {

    private final AssetInspectionItemMapper itemMapper;

    public AssetInspectionItemServiceImpl(AssetInspectionItemMapper itemMapper) {
        this.itemMapper = itemMapper;
    }

    @Override
    public List<AssetInspectionItem> listItems(AssetInspectionItem query) {
        return itemMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetInspectionItem> pageItems(Page<AssetInspectionItem> page, AssetInspectionItem query) {
        return itemMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetInspectionItem> buildQueryWrapper(AssetInspectionItem query) {
        LambdaQueryWrapper<AssetInspectionItem> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetInspectionItem::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetInspectionItem::getFactoryId, query.getFactoryId());
            if (StringUtils.hasText(query.getItemCode())) wrapper.like(AssetInspectionItem::getItemCode, query.getItemCode().trim());
            if (StringUtils.hasText(query.getItemName())) wrapper.like(AssetInspectionItem::getItemName, query.getItemName().trim());
            if (StringUtils.hasText(query.getItemCategory())) wrapper.eq(AssetInspectionItem::getItemCategory, query.getItemCategory().trim());
            if (StringUtils.hasText(query.getCheckMethod())) wrapper.eq(AssetInspectionItem::getCheckMethod, query.getCheckMethod().trim());
            if (query.getStatus() != null) wrapper.eq(AssetInspectionItem::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(AssetInspectionItem::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetInspectionItem getItemById(Long id) {
        if (id == null) throw new ServiceException("点检项目ID不能为空");
        AssetInspectionItem item = itemMapper.selectById(id);
        if (item == null) throw new ServiceException("点检项目不存在: " + id);
        return item;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createItem(AssetInspectionItem item) {
        if (item == null) throw new ServiceException("点检项目参数不能为空");
        validateCreate(item);
        checkItemCodeUnique(item.getItemCode().trim(), null);

        if (item.getCompanyId() == null) item.setCompanyId(0L);
        if (item.getFactoryId() == null) item.setFactoryId(0L);
        if (!StringUtils.hasText(item.getPlantCode())) item.setPlantCode("");
        item.setItemCode(item.getItemCode().trim());
        item.setItemName(item.getItemName().trim());
        item.setCheckMethod(item.getCheckMethod().trim());
        if (item.getRequiredFlag() == null) item.setRequiredFlag(1);
        if (item.getStatus() == null) item.setStatus(1);
        if (item.getVersion() == null) item.setVersion(0);

        itemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateItem(AssetInspectionItem incoming) {
        if (incoming == null || incoming.getId() == null) throw new ServiceException("更新时点检项目ID不能为空");
        AssetInspectionItem existing = getItemById(incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "点检项目");

        if (StringUtils.hasText(incoming.getItemCode())) {
            String code = incoming.getItemCode().trim();
            checkItemCodeUnique(code, existing.getId());
            existing.setItemCode(code);
        }
        if (StringUtils.hasText(incoming.getItemName())) existing.setItemName(incoming.getItemName().trim());
        if (StringUtils.hasText(incoming.getCheckMethod())) existing.setCheckMethod(incoming.getCheckMethod().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setItemCategory(incoming.getItemCategory());
        existing.setStandardValue(incoming.getStandardValue());
        existing.setMinValue(incoming.getMinValue());
        existing.setMaxValue(incoming.getMaxValue());
        existing.setUnit(incoming.getUnit());
        if (incoming.getRequiredFlag() != null) existing.setRequiredFlag(incoming.getRequiredFlag());
        if (incoming.getStatus() != null) existing.setStatus(incoming.getStatus());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(itemMapper.updateById(existing), "点检项目");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteItems(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除点检项目ID列表不能为空");
        return itemMapper.deleteBatchIds(ids) > 0;
    }

    private void validateCreate(AssetInspectionItem item) {
        if (!StringUtils.hasText(item.getItemCode())) throw new ServiceException("点检项目编码不能为空");
        if (!StringUtils.hasText(item.getItemName())) throw new ServiceException("点检项目名称不能为空");
        if (!StringUtils.hasText(item.getCheckMethod())) throw new ServiceException("检查方式不能为空");
    }

    private void checkItemCodeUnique(String itemCode, Long excludeId) {
        LambdaQueryWrapper<AssetInspectionItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionItem::getItemCode, itemCode);
        if (excludeId != null) wrapper.ne(AssetInspectionItem::getId, excludeId);
        if (itemMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("点检项目编码已存在: " + itemCode);
        }
    }
}
