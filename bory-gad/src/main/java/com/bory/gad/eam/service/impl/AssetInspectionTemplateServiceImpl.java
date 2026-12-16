package com.bory.gad.eam.service.impl;

import com.bory.gad.eam.domain.dto.AssetInspectionTemplateBundleDTO;
import com.bory.gad.eam.domain.AssetInspectionItem;
import com.bory.gad.eam.domain.AssetInspectionTemplate;
import com.bory.gad.eam.domain.AssetInspectionTemplateItem;
import com.bory.gad.eam.mapper.AssetInspectionItemMapper;
import com.bory.gad.eam.mapper.AssetInspectionTemplateItemMapper;
import com.bory.gad.eam.mapper.AssetInspectionTemplateMapper;
import com.bory.gad.eam.service.IAssetInspectionTemplateService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AssetInspectionTemplateServiceImpl implements IAssetInspectionTemplateService {

    private final AssetInspectionTemplateMapper templateMapper;
    private final AssetInspectionTemplateItemMapper templateItemMapper;
    private final AssetInspectionItemMapper itemMapper;

    public AssetInspectionTemplateServiceImpl(AssetInspectionTemplateMapper templateMapper,
                                              AssetInspectionTemplateItemMapper templateItemMapper,
                                              AssetInspectionItemMapper itemMapper) {
        this.templateMapper = templateMapper;
        this.templateItemMapper = templateItemMapper;
        this.itemMapper = itemMapper;
    }

    @Override
    public List<AssetInspectionTemplate> listTemplates(AssetInspectionTemplate query) {
        return templateMapper.selectList(buildQueryWrapper(query));
    }

    @Override
    public IPage<AssetInspectionTemplate> pageTemplates(Page<AssetInspectionTemplate> page, AssetInspectionTemplate query) {
        return templateMapper.selectPage(page, buildQueryWrapper(query));
    }

    private LambdaQueryWrapper<AssetInspectionTemplate> buildQueryWrapper(AssetInspectionTemplate query) {
        LambdaQueryWrapper<AssetInspectionTemplate> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (query.getCompanyId() != null) wrapper.eq(AssetInspectionTemplate::getCompanyId, query.getCompanyId());
            if (query.getFactoryId() != null) wrapper.eq(AssetInspectionTemplate::getFactoryId, query.getFactoryId());
            if (StringUtils.hasText(query.getTemplateCode())) wrapper.like(AssetInspectionTemplate::getTemplateCode, query.getTemplateCode().trim());
            if (StringUtils.hasText(query.getTemplateName())) wrapper.like(AssetInspectionTemplate::getTemplateName, query.getTemplateName().trim());
            if (StringUtils.hasText(query.getBusinessType())) wrapper.eq(AssetInspectionTemplate::getBusinessType, query.getBusinessType().trim());
            if (StringUtils.hasText(query.getInspectionType())) wrapper.eq(AssetInspectionTemplate::getInspectionType, query.getInspectionType().trim());
            if (StringUtils.hasText(query.getStatus())) wrapper.eq(AssetInspectionTemplate::getStatus, query.getStatus().trim());
        }
        wrapper.orderByDesc(AssetInspectionTemplate::getGmtCreate);
        return wrapper;
    }

    @Override
    public AssetInspectionTemplateBundleDTO getTemplateBundle(Long templateId) {
        if (templateId == null) throw new ServiceException("点检模板ID不能为空");
        AssetInspectionTemplate template = templateMapper.selectById(templateId);
        if (template == null) throw new ServiceException("点检模板不存在: " + templateId);
        AssetInspectionTemplateBundleDTO bundle = new AssetInspectionTemplateBundleDTO();
        bundle.setTemplate(template);
        List<AssetInspectionTemplateItem> items = listTemplateItems(templateId);
        fillItemDisplay(items);
        bundle.setItems(items);
        return bundle;
    }

    /** 模板项回填项目库展示字段（itemCode/itemName/checkMethod/unit/库默认值，不落库） */
    private void fillItemDisplay(List<AssetInspectionTemplateItem> items) {
        if (items == null || items.isEmpty()) return;
        List<Long> itemIds = items.stream().map(AssetInspectionTemplateItem::getItemId)
                .filter(Objects::nonNull).distinct().toList();
        if (itemIds.isEmpty()) return;
        Map<Long, AssetInspectionItem> byId = itemMapper.selectBatchIds(itemIds).stream()
                .collect(Collectors.toMap(AssetInspectionItem::getId, i -> i, (a, b) -> a));
        for (AssetInspectionTemplateItem item : items) {
            AssetInspectionItem lib = byId.get(item.getItemId());
            if (lib == null) continue;
            item.setItemCode(lib.getItemCode());
            item.setItemName(lib.getItemName());
            item.setCheckMethod(lib.getCheckMethod());
            item.setUnit(lib.getUnit());
            item.setItemStandardValue(lib.getStandardValue());
            item.setItemMinValue(lib.getMinValue());
            item.setItemMaxValue(lib.getMaxValue());
        }
    }

    @Override
    public List<AssetInspectionTemplateItem> listTemplateItems(Long templateId) {
        if (templateId == null) throw new ServiceException("点检模板ID不能为空");
        LambdaQueryWrapper<AssetInspectionTemplateItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionTemplateItem::getTemplateId, templateId)
                .orderByAsc(AssetInspectionTemplateItem::getSortOrder)
                .orderByAsc(AssetInspectionTemplateItem::getId);
        return templateItemMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTemplate(AssetInspectionTemplateBundleDTO dto) {
        if (dto == null || dto.getTemplate() == null) throw new ServiceException("点检模板参数不能为空");
        AssetInspectionTemplate template = dto.getTemplate();
        validateTemplateCreate(template);
        checkTemplateCodeUnique(template.getTemplateCode().trim(), null);

        if (template.getCompanyId() == null) template.setCompanyId(0L);
        if (template.getFactoryId() == null) template.setFactoryId(0L);
        if (!StringUtils.hasText(template.getPlantCode())) template.setPlantCode("");
        template.setTemplateCode(template.getTemplateCode().trim());
        template.setTemplateName(template.getTemplateName().trim());
        template.setBusinessType(template.getBusinessType().trim());
        template.setInspectionType(template.getInspectionType().trim());
        template.setStatus(template.getStatus().trim());
        if (template.getVersion() == null) template.setVersion(0);

        templateMapper.insert(template);
        saveTemplateItems(template, dto.getItems());
        return template.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTemplate(AssetInspectionTemplateBundleDTO dto) {
        if (dto == null || dto.getTemplate() == null || dto.getTemplate().getId() == null) {
            throw new ServiceException("更新时点检模板ID不能为空");
        }
        AssetInspectionTemplate incoming = dto.getTemplate();
        AssetInspectionTemplate existing = templateMapper.selectById(incoming.getId());
        if (existing == null) throw new ServiceException("点检模板不存在: " + incoming.getId());

        OptimisticLockUtils.requireVersion(incoming.getVersion(), "点检模板");

        if (StringUtils.hasText(incoming.getTemplateCode())) {
            String code = incoming.getTemplateCode().trim();
            checkTemplateCodeUnique(code, existing.getId());
            existing.setTemplateCode(code);
        }
        if (StringUtils.hasText(incoming.getTemplateName())) existing.setTemplateName(incoming.getTemplateName().trim());
        if (StringUtils.hasText(incoming.getBusinessType())) existing.setBusinessType(incoming.getBusinessType().trim());
        if (StringUtils.hasText(incoming.getInspectionType())) existing.setInspectionType(incoming.getInspectionType().trim());
        if (incoming.getTemplateVersion() != null) existing.setTemplateVersion(incoming.getTemplateVersion());
        if (StringUtils.hasText(incoming.getStatus())) existing.setStatus(incoming.getStatus().trim());
        if (incoming.getCompanyId() != null) existing.setCompanyId(incoming.getCompanyId());
        if (incoming.getFactoryId() != null) existing.setFactoryId(incoming.getFactoryId());
        if (incoming.getPlantCode() != null) existing.setPlantCode(incoming.getPlantCode());
        existing.setDescription(incoming.getDescription());
        existing.setRemark(incoming.getRemark());
        if (incoming.getUpdateBy() != null) existing.setUpdateBy(incoming.getUpdateBy());

        OptimisticLockUtils.checkUpdated(templateMapper.updateById(existing), "点检模板");

        if (dto.getItems() != null) {
            LambdaQueryWrapper<AssetInspectionTemplateItem> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(AssetInspectionTemplateItem::getTemplateId, existing.getId());
            templateItemMapper.delete(delWrapper);
            saveTemplateItems(existing, dto.getItems());
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTemplates(List<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new ServiceException("待删除点检模板ID列表不能为空");
        for (Long templateId : ids) {
            LambdaQueryWrapper<AssetInspectionTemplateItem> itemWrapper = new LambdaQueryWrapper<>();
            itemWrapper.eq(AssetInspectionTemplateItem::getTemplateId, templateId);
            templateItemMapper.delete(itemWrapper);
        }
        return templateMapper.deleteBatchIds(ids) > 0;
    }

    private void saveTemplateItems(AssetInspectionTemplate template, List<AssetInspectionTemplateItem> items) {
        if (items == null || items.isEmpty()) return;
        for (int i = 0; i < items.size(); i++) {
            AssetInspectionTemplateItem item = items.get(i);
            if (item == null || item.getItemId() == null) {
                throw new ServiceException("模板项中的点检项目ID不能为空");
            }
            item.setId(null);
            item.setCompanyId(template.getCompanyId());
            item.setFactoryId(template.getFactoryId());
            item.setPlantCode(template.getPlantCode());
            item.setTemplateId(template.getId());
            if (item.getSortOrder() == null) item.setSortOrder(i + 1);
            if (item.getRequiredFlag() == null) item.setRequiredFlag(1);
            if (item.getVersion() == null) item.setVersion(0);
            templateItemMapper.insert(item);
        }
    }

    private void validateTemplateCreate(AssetInspectionTemplate template) {
        if (!StringUtils.hasText(template.getTemplateCode())) throw new ServiceException("模板编码不能为空");
        if (!StringUtils.hasText(template.getTemplateName())) throw new ServiceException("模板名称不能为空");
        if (!StringUtils.hasText(template.getBusinessType())) throw new ServiceException("业务类型不能为空");
        if (!StringUtils.hasText(template.getInspectionType())) throw new ServiceException("点检类型不能为空");
        if (template.getTemplateVersion() == null) throw new ServiceException("模板版本号不能为空");
        if (!StringUtils.hasText(template.getStatus())) throw new ServiceException("模板状态不能为空");
    }

    private void checkTemplateCodeUnique(String templateCode, Long excludeId) {
        LambdaQueryWrapper<AssetInspectionTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AssetInspectionTemplate::getTemplateCode, templateCode);
        if (excludeId != null) wrapper.ne(AssetInspectionTemplate::getId, excludeId);
        if (templateMapper.selectCount(wrapper) > 0) {
            throw new ServiceException("点检模板编码已存在: " + templateCode);
        }
    }
}
