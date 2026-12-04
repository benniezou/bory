package com.bory.qc.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialMapper;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.QcItem;
import com.bory.qc.domain.dto.QcBaselineSaveDTO;
import com.bory.qc.mapper.QcBaselineMapper;
import com.bory.qc.mapper.QcItemMapper;
import com.bory.qc.service.IQcBaselineService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 检验标准服务实现
 * <p>
 * 匹配口径（design 2.2）：只取启用中、处于生效期的 IQC 基线，按「指定供应商 &gt; 指定物料 &gt;
 * 指定分类 &gt; 通用」优先，同级取生效日期新、版本高，命中第一条；无命中返回 null 由调用方免检。
 * 基线属配置数据，一次拉取 IQC 全量后在 Java 内过滤排序，避免把日期比较下沉到各库的日期函数。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class QcBaselineServiceImpl implements IQcBaselineService
{
    /** 检验类型：来料检验 */
    private static final String INSP_TYPE_IQC = "IQC";

    /** 基线状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 默认版本号 */
    private static final String DEFAULT_VERSION = "V1.0";

    /** 默认抽样方案 */
    private static final String DEFAULT_SAMPLING_PLAN = "GB2828_NORMAL";

    /**
     * 匹配优先级：指定供应商 &gt; 指定物料 &gt; 指定分类 &gt; 生效日期新 &gt; 版本高。
     * 布尔升序把 false（非空，即限定范围更窄）排在前面。
     */
    private static final Comparator<QcBaseline> MATCH_PRIORITY = Comparator
            .comparing((QcBaseline baseline) -> baseline.getSupplierId() == null)
            .thenComparing(baseline -> baseline.getMaterialId() == null)
            .thenComparing(baseline -> baseline.getCategoryId() == null)
            .thenComparing(QcBaseline::getEffectiveDate, Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
            .thenComparing(QcBaseline::getVersion, Comparator.nullsLast(Comparator.<String>reverseOrder()));

    @Autowired
    private QcBaselineMapper baselineMapper;

    @Autowired
    private QcItemMapper itemMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Override
    public IPage<QcBaseline> selectBaselinePage(Page<QcBaseline> page, QcBaseline query)
    {
        QcBaseline q = query == null ? new QcBaseline() : query;
        LambdaQueryWrapper<QcBaseline> wrapper = new LambdaQueryWrapper<QcBaseline>()
                .like(StringUtils.hasText(q.getBaselineCode()), QcBaseline::getBaselineCode, q.getBaselineCode())
                .like(StringUtils.hasText(q.getBaselineName()), QcBaseline::getBaselineName, q.getBaselineName())
                .eq(StringUtils.hasText(q.getInspType()), QcBaseline::getInspType, q.getInspType())
                .eq(q.getMaterialId() != null, QcBaseline::getMaterialId, q.getMaterialId())
                .eq(q.getCategoryId() != null, QcBaseline::getCategoryId, q.getCategoryId())
                .eq(q.getSupplierId() != null, QcBaseline::getSupplierId, q.getSupplierId())
                .eq(StringUtils.hasText(q.getStatus()), QcBaseline::getStatus, q.getStatus())
                .orderByDesc(QcBaseline::getGmtCreate)
                .orderByDesc(QcBaseline::getId);
        return baselineMapper.selectPage(page, wrapper);
    }

    @Override
    public QcBaseline selectBaselineDetail(Long id)
    {
        QcBaseline baseline = id == null ? null : baselineMapper.selectById(id);
        if (baseline == null)
        {
            throw new ServiceException("检验标准不存在或已删除");
        }
        baseline.setItems(itemMapper.selectList(new LambdaQueryWrapper<QcItem>()
                .eq(QcItem::getBaselineId, id)
                .orderByAsc(QcItem::getSortOrder)
                .orderByAsc(QcItem::getId)));
        return baseline;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveBaseline(QcBaselineSaveDTO dto, String operator)
    {
        validateBaseline(dto);
        QcBaseline baseline = toEntity(dto);
        if (dto.getId() == null)
        {
            assertCodeVersionUnique(baseline, null);
            baseline.setCreateBy(operator);
            baseline.setUpdateBy(operator);
            try
            {
                baselineMapper.insert(baseline);
            }
            catch (DuplicateKeyException e)
            {
                // 并发新建同编码同版本：预校验可能同时通过，唯一键兜底
                throw new ServiceException("检验标准编码[" + baseline.getBaselineCode()
                        + "]版本[" + baseline.getVersion() + "]已存在");
            }
            replaceItems(baseline.getId(), dto.getItems(), operator);
            return baseline.getId();
        }

        QcBaseline existing = baselineMapper.selectById(dto.getId());
        if (existing == null)
        {
            throw new ServiceException("检验标准不存在或已删除");
        }
        assertCodeVersionUnique(baseline, dto.getId());
        updateBaseline(dto.getId(), baseline, operator);
        replaceItems(dto.getId(), dto.getItems(), operator);
        return dto.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeBaseline(Long id, String operator)
    {
        if (id == null)
        {
            throw new ServiceException("检验标准ID不能为空");
        }
        if (baselineMapper.selectById(id) == null)
        {
            throw new ServiceException("检验标准不存在或已删除");
        }
        itemMapper.delete(new LambdaQueryWrapper<QcItem>().eq(QcItem::getBaselineId, id));
        baselineMapper.deleteById(id);
    }

    @Override
    public QcBaseline resolveIqcBaseline(Long materialId, Long categoryId, Long supplierId)
    {
        return pick(matchCandidates(), materialId, categoryId, supplierId);
    }

    @Override
    public Map<Long, QcBaseline> resolveIqcBaselines(Collection<Long> materialIds, Long supplierId)
    {
        if (materialIds == null || materialIds.isEmpty())
        {
            return Map.of();
        }
        Set<Long> distinctIds = new LinkedHashSet<>(materialIds);
        Map<Long, Long> categoryByMaterial = new HashMap<>();
        List<Material> materials = materialMapper.selectBatchIds(distinctIds);
        if (materials != null)
        {
            for (Material material : materials)
            {
                categoryByMaterial.put(material.getId(), material.getCategoryId());
            }
        }

        List<QcBaseline> candidates = matchCandidates();
        Map<Long, QcBaseline> matched = new LinkedHashMap<>();
        for (Long materialId : distinctIds)
        {
            QcBaseline baseline = pick(candidates, materialId, categoryByMaterial.get(materialId), supplierId);
            if (baseline != null)
            {
                matched.put(materialId, baseline);
            }
        }
        return matched;
    }

    /**
     * 拉取 IQC 基线候选（逻辑删除由 @TableLogic 过滤），启用与生效期在 Java 内判定。
     */
    private List<QcBaseline> matchCandidates()
    {
        List<QcBaseline> rows = baselineMapper.selectList(new LambdaQueryWrapper<QcBaseline>()
                .eq(QcBaseline::getInspType, INSP_TYPE_IQC));
        return rows == null ? new ArrayList<>() : rows;
    }

    /**
     * 在候选集合中按范围匹配 + 优先级排序取首条。
     */
    private QcBaseline pick(List<QcBaseline> candidates, Long materialId, Long categoryId, Long supplierId)
    {
        LocalDate today = LocalDate.now();
        return candidates.stream()
                .filter(baseline -> inEffect(baseline, today))
                .filter(baseline -> matchesScope(baseline.getMaterialId(), materialId))
                .filter(baseline -> matchesScope(baseline.getCategoryId(), categoryId))
                .filter(baseline -> matchesScope(baseline.getSupplierId(), supplierId))
                .min(MATCH_PRIORITY)
                .orElse(null);
    }

    private boolean inEffect(QcBaseline baseline, LocalDate today)
    {
        if (!STATUS_NORMAL.equals(baseline.getStatus()))
        {
            return false;
        }
        if (baseline.getEffectiveDate() != null && baseline.getEffectiveDate().isAfter(today))
        {
            return false;
        }
        return baseline.getExpiryDate() == null || !baseline.getExpiryDate().isBefore(today);
    }

    /**
     * 基线限定值为空表示不限；非空时必须与请求值一致。请求值为空时只能命中不限基线。
     */
    private boolean matchesScope(Long baselineValue, Long requestedValue)
    {
        return baselineValue == null || baselineValue.equals(requestedValue);
    }

    private QcBaseline toEntity(QcBaselineSaveDTO dto)
    {
        QcBaseline baseline = new QcBaseline();
        baseline.setId(dto.getId());
        baseline.setBaselineCode(dto.getBaselineCode().trim());
        baseline.setBaselineName(dto.getBaselineName().trim());
        baseline.setInspType(dto.getInspType());
        baseline.setMaterialId(dto.getMaterialId());
        baseline.setMaterialCode(resolveMaterialCode(dto.getMaterialId()));
        baseline.setCategoryId(dto.getCategoryId());
        baseline.setSupplierId(dto.getSupplierId());
        baseline.setVersion(StringUtils.hasText(dto.getVersion()) ? dto.getVersion().trim() : DEFAULT_VERSION);
        baseline.setSamplingPlan(StringUtils.hasText(dto.getSamplingPlan()) ? dto.getSamplingPlan() : DEFAULT_SAMPLING_PLAN);
        baseline.setAqlMajor(dto.getAqlMajor());
        baseline.setAqlMinor(dto.getAqlMinor());
        baseline.setStatus(StringUtils.hasText(dto.getStatus()) ? dto.getStatus() : STATUS_NORMAL);
        baseline.setEffectiveDate(dto.getEffectiveDate());
        baseline.setExpiryDate(dto.getExpiryDate());
        baseline.setRemark(dto.getRemark());
        return baseline;
    }

    /**
     * 物料编码以物料主档为准，前端不再回传快照。
     */
    private String resolveMaterialCode(Long materialId)
    {
        if (materialId == null)
        {
            return null;
        }
        Material material = materialMapper.selectById(materialId);
        if (material == null)
        {
            throw new ServiceException("适用物料不存在或已删除");
        }
        return material.getMaterialCode();
    }

    private void assertCodeVersionUnique(QcBaseline baseline, Long excludeId)
    {
        Long count = baselineMapper.selectCount(new LambdaQueryWrapper<QcBaseline>()
                .eq(QcBaseline::getBaselineCode, baseline.getBaselineCode())
                .eq(QcBaseline::getVersion, baseline.getVersion())
                .ne(excludeId != null, QcBaseline::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException("检验标准编码[" + baseline.getBaselineCode()
                    + "]版本[" + baseline.getVersion() + "]已存在");
        }
    }

    /**
     * 修改走显式 set：适用物料/分类/供应商等可选字段允许清空，
     * updateById 的 NOT_NULL 策略会把 null 当“不修改”，导致范围收不回来。
     */
    private void updateBaseline(Long id, QcBaseline baseline, String operator)
    {
        baselineMapper.update(null, new LambdaUpdateWrapper<QcBaseline>()
                .eq(QcBaseline::getId, id)
                .set(QcBaseline::getBaselineCode, baseline.getBaselineCode())
                .set(QcBaseline::getBaselineName, baseline.getBaselineName())
                .set(QcBaseline::getInspType, baseline.getInspType())
                .set(QcBaseline::getMaterialId, baseline.getMaterialId())
                .set(QcBaseline::getMaterialCode, baseline.getMaterialCode())
                .set(QcBaseline::getCategoryId, baseline.getCategoryId())
                .set(QcBaseline::getSupplierId, baseline.getSupplierId())
                .set(QcBaseline::getVersion, baseline.getVersion())
                .set(QcBaseline::getSamplingPlan, baseline.getSamplingPlan())
                .set(QcBaseline::getAqlMajor, baseline.getAqlMajor())
                .set(QcBaseline::getAqlMinor, baseline.getAqlMinor())
                .set(QcBaseline::getStatus, baseline.getStatus())
                .set(QcBaseline::getEffectiveDate, baseline.getEffectiveDate())
                .set(QcBaseline::getExpiryDate, baseline.getExpiryDate())
                .set(QcBaseline::getRemark, baseline.getRemark())
                .set(QcBaseline::getUpdateBy, operator)
                .set(QcBaseline::getGmtModified, new Date()));
    }

    /**
     * 项目明细整单替换：旧行逻辑删除后按提交顺序重建，排序号缺省按提交顺序编号。
     */
    private void replaceItems(Long baselineId, List<QcItem> items, String operator)
    {
        itemMapper.delete(new LambdaQueryWrapper<QcItem>().eq(QcItem::getBaselineId, baselineId));
        if (items == null || items.isEmpty())
        {
            return;
        }
        int index = 1;
        for (QcItem item : items)
        {
            item.setId(null);
            item.setBaselineId(baselineId);
            item.setDelFlag(null);
            item.setSortOrder(item.getSortOrder() == null ? index : item.getSortOrder());
            item.setCreateBy(operator);
            item.setUpdateBy(operator);
            itemMapper.insert(item);
            index++;
        }
    }

    private void validateBaseline(QcBaselineSaveDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("检验标准不能为空");
        }
        if (!StringUtils.hasText(dto.getBaselineCode()))
        {
            throw new ServiceException("检验标准编码不能为空");
        }
        if (!StringUtils.hasText(dto.getBaselineName()))
        {
            throw new ServiceException("检验标准名称不能为空");
        }
        if (!StringUtils.hasText(dto.getInspType()))
        {
            throw new ServiceException("检验类型不能为空");
        }
        if (dto.getEffectiveDate() != null && dto.getExpiryDate() != null
                && dto.getExpiryDate().isBefore(dto.getEffectiveDate()))
        {
            throw new ServiceException("失效日期不能早于生效日期");
        }
        Set<String> itemCodes = new HashSet<>();
        List<QcItem> items = dto.getItems();
        for (int i = 0; items != null && i < items.size(); i++)
        {
            QcItem item = items.get(i);
            if (item == null || !StringUtils.hasText(item.getItemCode()) || !StringUtils.hasText(item.getItemName()))
            {
                throw new ServiceException(String.format("第 %d 个检验项目的编码与名称不能为空", i + 1));
            }
            if (!itemCodes.add(item.getItemCode().trim()))
            {
                throw new ServiceException("检验项目编码[" + item.getItemCode() + "]重复");
            }
        }
    }
}
