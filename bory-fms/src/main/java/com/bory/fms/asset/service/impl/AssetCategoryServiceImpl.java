package com.bory.fms.asset.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetCategoryConstants;
import com.bory.fms.asset.domain.AssetCategoryDepreciation;
import com.bory.fms.asset.domain.AssetDepreciationPolicy;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.dto.AssetCategoryMoveDTO;
import com.bory.fms.asset.domain.dto.AssetCategoryQuery;
import com.bory.fms.asset.domain.dto.AssetCategorySaveDTO;
import com.bory.fms.asset.domain.vo.AssetCategoryDetailVO;
import com.bory.fms.asset.domain.vo.AssetCategoryDepreciationVO;
import com.bory.fms.asset.domain.vo.AssetCategoryTreeVO;
import com.bory.fms.asset.domain.vo.AssetCategoryUsageAssetVO;
import com.bory.fms.asset.domain.vo.AssetCategoryUsageVO;
import com.bory.fms.asset.domain.vo.AssetDepreciationPolicyVO;
import com.bory.fms.asset.mapper.AssetCategoryDepreciationMapper;
import com.bory.fms.asset.mapper.AssetCategoryMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import com.bory.fms.asset.service.IAssetCategoryService;
import com.bory.fms.asset.service.impl.support.AssetCategoryNationalData;
import com.bory.fms.asset.service.impl.support.AssetCategorySeedData;
import com.bory.fms.asset.service.impl.support.AssetDepreciationRates;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 固定资产分类字典 Service 实现
 * <p>
 * 树结构规则：category_path 保存祖先ID路径（含自身），移动节点时重算子树层级与路径；
 * 资产只能选择启用的末级分类；已被资产引用的分类禁止删除、禁止改编码、禁止移动。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Service
public class AssetCategoryServiceImpl implements IAssetCategoryService
{
    private static final String DEL_FLAG_DELETED = "2";

    /** 资产摘要最多展示条数 */
    private static final int USAGE_SAMPLE_LIMIT = 20;

    @Autowired
    private AssetCategoryMapper categoryMapper;

    @Autowired
    private AssetCategoryDepreciationMapper depreciationMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Override
    public List<AssetCategoryTreeVO> selectCategoryTree(AssetCategoryQuery query)
    {
        LambdaQueryWrapper<AssetCategory> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getKeyword()))
            {
                String keyword = query.getKeyword().trim();
                wrapper.and(w -> w.like(AssetCategory::getCategoryCode, keyword)
                        .or().like(AssetCategory::getCategoryName, keyword));
            }
            if (query.getStatus() != null)
            {
                wrapper.eq(AssetCategory::getStatus, query.getStatus());
            }
        }
        wrapper.orderByAsc(AssetCategory::getCategoryLevel)
                .orderByAsc(AssetCategory::getSortOrder)
                .orderByAsc(AssetCategory::getId);
        return buildTree(categoryMapper.selectList(wrapper), false);
    }

    @Override
    public List<AssetCategoryTreeVO> selectAvailableLeafTree()
    {
        LambdaQueryWrapper<AssetCategory> wrapper = new LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getStatus, AssetCategoryConstants.STATUS_ENABLED)
                .orderByAsc(AssetCategory::getCategoryLevel)
                .orderByAsc(AssetCategory::getSortOrder)
                .orderByAsc(AssetCategory::getId);
        return buildTree(categoryMapper.selectList(wrapper), true);
    }

    @Override
    public AssetCategoryDetailVO selectCategoryDetail(Long id)
    {
        AssetCategory category = requireCategory(id);
        AssetCategoryDetailVO detail = new AssetCategoryDetailVO();
        detail.setCategory(category);
        detail.setAssetCount(countAssets(id));
        AssetCategoryDepreciation rule = depreciationMapper.selectOne(
                new LambdaQueryWrapper<AssetCategoryDepreciation>()
                        .eq(AssetCategoryDepreciation::getCategoryId, id)
                        .last("LIMIT 1"));
        detail.setDepreciation(toDepreciationVO(id, rule));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(AssetCategorySaveDTO dto)
    {
        AssetCategory parent = null;
        int level = 1;
        String parentPath = "/";
        if (dto.getParentId() != null)
        {
            parent = requireCategory(dto.getParentId());
            if (!isEnabled(parent))
            {
                throw new ServiceException("上级分类已停用，不能新增下级分类");
            }
            level = parent.getCategoryLevel() + 1;
            if (level > AssetCategoryConstants.MAX_LEVEL)
            {
                throw new ServiceException("分类层级不能超过" + AssetCategoryConstants.MAX_LEVEL + "级");
            }
            parentPath = parent.getCategoryPath();
        }

        // 编码留空自动生成（一级分配 A-Z 字母，下级为「上级编码 + 两位序号」）；手工填写优先
        String code = StringUtils.isEmpty(dto.getCategoryCode())
                ? generateCategoryCode(parent)
                : normalizeCode(dto.getCategoryCode(), true);
        if (categoryMapper.countByCodeIncludeDeleted(code) > 0)
        {
            throw new ServiceException("分类编码已存在：" + code);
        }

        int status = dto.getStatus() == null ? AssetCategoryConstants.STATUS_ENABLED : dto.getStatus();
        validateStatusValue(status);

        long id = IdWorker.getId();
        AssetCategory category = new AssetCategory();
        category.setId(id);
        category.setParentId(parent == null ? null : parent.getId());
        category.setCategoryCode(code);
        category.setNationalCode(trimToNull(dto.getNationalCode()));
        category.setCategoryName(dto.getCategoryName().trim());
        category.setCategoryLevel(level);
        category.setCategoryPath(parentPath + id + "/");
        category.setIsLeaf(1);
        category.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        category.setStatus(status);
        category.setDescription(dto.getDescription());
        category.setRemark(dto.getRemark());
        try
        {
            categoryMapper.insert(category);
        }
        catch (DuplicateKeyException e)
        {
            // 预检与 insert 之间有并发窗口：兜住唯一索引冲突，不把 SQL 原文泄露给前端
            throw new ServiceException("分类编码已存在：" + code);
        }

        if (parent != null && !Integer.valueOf(0).equals(parent.getIsLeaf()))
        {
            parent.setIsLeaf(0);
            categoryMapper.updateById(parent);
        }
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(AssetCategorySaveDTO dto)
    {
        if (dto.getId() == null)
        {
            throw new ServiceException("分类ID不能为空");
        }
        AssetCategory existing = requireCategory(dto.getId());
        if (dto.getParentId() != null && !Objects.equals(dto.getParentId(), existing.getParentId()))
        {
            throw new ServiceException("上级分类请通过「移动分类」调整");
        }

        String code = existing.getCategoryCode();
        if (StringUtils.isNotEmpty(dto.getCategoryCode()))
        {
            String newCode = normalizeCode(dto.getCategoryCode(), true);
            if (!newCode.equals(code))
            {
                if (countAssets(existing.getId()) > 0)
                {
                    throw new ServiceException("分类已被资产引用，分类编码不允许修改");
                }
                if (categoryMapper.countByCodeIncludeDeletedExcludeId(newCode, existing.getId()) > 0)
                {
                    throw new ServiceException("分类编码已存在：" + newCode);
                }
                code = newCode;
            }
        }

        int status = existing.getStatus();
        if (dto.getStatus() != null)
        {
            validateStatusValue(dto.getStatus());
            validateStatusChange(existing, dto.getStatus());
            status = dto.getStatus();
        }

        LambdaUpdateWrapper<AssetCategory> update = new LambdaUpdateWrapper<AssetCategory>()
                .eq(AssetCategory::getId, existing.getId())
                .set(AssetCategory::getCategoryCode, code)
                .set(AssetCategory::getNationalCode,
                        StringUtils.isEmpty(dto.getNationalCode())
                                ? existing.getNationalCode()
                                : dto.getNationalCode().trim())
                .set(AssetCategory::getCategoryName, dto.getCategoryName().trim())
                .set(AssetCategory::getSortOrder,
                        dto.getSortOrder() == null ? existing.getSortOrder() : dto.getSortOrder())
                .set(AssetCategory::getStatus, status)
                .set(AssetCategory::getDescription, dto.getDescription())
                .set(AssetCategory::getRemark, dto.getRemark());
        categoryMapper.update(null, update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveCategory(AssetCategoryMoveDTO dto)
    {
        AssetCategory node = requireCategory(dto.getId());
        Long newParentId = dto.getParentId();
        if (Objects.equals(newParentId, node.getParentId()))
        {
            return;
        }
        if (newParentId != null && newParentId.equals(node.getId()))
        {
            throw new ServiceException("不能把分类移动到自身下面");
        }

        AssetCategory newParent = null;
        String newParentPath = "/";
        int newLevel = 1;
        if (newParentId != null)
        {
            newParent = requireCategory(newParentId);
            if (!isEnabled(newParent))
            {
                throw new ServiceException("目标上级分类已停用");
            }
            if (newParent.getCategoryPath().startsWith(node.getCategoryPath()))
            {
                throw new ServiceException("不能把分类移动到自身或下级分类下面");
            }
            newParentPath = newParent.getCategoryPath();
            newLevel = newParent.getCategoryLevel() + 1;
        }

        // 节点自身 + 全部后代（category_path 以节点路径为前缀）
        List<AssetCategory> subtree = categoryMapper.selectList(new LambdaQueryWrapper<AssetCategory>()
                .and(w -> w.eq(AssetCategory::getId, node.getId())
                        .or().likeRight(AssetCategory::getCategoryPath, node.getCategoryPath()))
                .orderByAsc(AssetCategory::getCategoryLevel));
        int maxLevel = subtree.stream().mapToInt(AssetCategory::getCategoryLevel)
                .max().orElse(node.getCategoryLevel());
        int delta = newLevel - node.getCategoryLevel();
        if (maxLevel + delta > AssetCategoryConstants.MAX_LEVEL)
        {
            throw new ServiceException("移动后分类层级将超过" + AssetCategoryConstants.MAX_LEVEL + "级");
        }

        List<Long> subtreeIds = new ArrayList<>();
        for (AssetCategory row : subtree)
        {
            subtreeIds.add(row.getId());
        }
        long referenced = assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfo>()
                .in(AssetInfo::getCategoryId, subtreeIds));
        if (referenced > 0)
        {
            // 第一版禁止移动已被引用的分类，避免历史资产的分类关系与快照产生歧义
            throw new ServiceException("分类或其下级已被资产引用，第一版不允许移动");
        }

        String oldPrefix = node.getCategoryPath();
        String newPrefix = newParentPath + node.getId() + "/";
        for (AssetCategory row : subtree)
        {
            String suffix = row.getCategoryPath().substring(oldPrefix.length());
            LambdaUpdateWrapper<AssetCategory> update = new LambdaUpdateWrapper<AssetCategory>()
                    .eq(AssetCategory::getId, row.getId())
                    .set(AssetCategory::getCategoryPath, newPrefix + suffix)
                    .set(AssetCategory::getCategoryLevel, row.getCategoryLevel() + delta);
            if (Objects.equals(row.getId(), node.getId()))
            {
                // 仅被移动节点换父级；后代的 parent_id 保持不变
                update.set(AssetCategory::getParentId, newParentId);
            }
            categoryMapper.update(null, update);
        }

        refreshLeaf(node.getParentId());
        if (newParent != null)
        {
            newParent.setIsLeaf(0);
            categoryMapper.updateById(newParent);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status)
    {
        validateStatusValue(status);
        AssetCategory category = requireCategory(id);
        if (Objects.equals(category.getStatus(), status))
        {
            return;
        }
        validateStatusChange(category, status);
        LambdaUpdateWrapper<AssetCategory> update = new LambdaUpdateWrapper<AssetCategory>()
                .eq(AssetCategory::getId, id)
                .set(AssetCategory::getStatus, status);
        categoryMapper.update(null, update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id)
    {
        AssetCategory category = requireCategory(id);
        long children = categoryMapper.selectCount(new LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getParentId, id));
        if (children > 0)
        {
            throw new ServiceException("存在下级分类，不能删除");
        }
        if (countAssets(id) > 0)
        {
            throw new ServiceException("分类已被资产引用，不能删除，请改为停用");
        }
        categoryMapper.deleteById(id);
        refreshLeaf(category.getParentId());
    }

    @Override
    public AssetCategoryUsageVO selectUsage(Long id)
    {
        AssetCategory category = requireCategory(id);
        AssetCategoryUsageVO usage = new AssetCategoryUsageVO();
        usage.setCategoryId(category.getId());
        usage.setCategoryCode(category.getCategoryCode());
        usage.setCategoryName(category.getCategoryName());
        usage.setAssetCount(countAssets(id));

        List<AssetInfo> assets = assetInfoMapper.selectList(new LambdaQueryWrapper<AssetInfo>()
                .select(AssetInfo::getId, AssetInfo::getAssetCode, AssetInfo::getAssetName,
                        AssetInfo::getAssetStatus, AssetInfo::getOriginalValue, AssetInfo::getNetValue)
                .eq(AssetInfo::getCategoryId, id)
                .orderByAsc(AssetInfo::getAssetCode)
                .last("LIMIT " + USAGE_SAMPLE_LIMIT));
        List<AssetCategoryUsageAssetVO> rows = new ArrayList<>();
        for (AssetInfo asset : assets)
        {
            AssetCategoryUsageAssetVO row = new AssetCategoryUsageAssetVO();
            row.setId(asset.getId());
            row.setAssetCode(asset.getAssetCode());
            row.setAssetName(asset.getAssetName());
            row.setAssetStatus(asset.getAssetStatus());
            row.setOriginalValue(asset.getOriginalValue());
            row.setNetValue(asset.getNetValue());
            rows.add(row);
        }
        usage.setAssets(rows);
        return usage;
    }

    @Override
    public AssetCategory requireEnabledLeafCategory(Long categoryId)
    {
        AssetCategory category = requireCategory(categoryId);
        if (!isEnabled(category))
        {
            throw new ServiceException("资产分类已停用：" + category.getCategoryName());
        }
        if (!Integer.valueOf(1).equals(category.getIsLeaf()))
        {
            throw new ServiceException("只能选择末级资产分类：" + category.getCategoryName());
        }
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> seedDefaultCategories()
    {
        List<AssetCategory> existingRows = categoryMapper.selectAllIncludeDeleted();
        Map<String, AssetCategory> byCode = new LinkedHashMap<>();
        for (AssetCategory row : existingRows)
        {
            byCode.put(row.getCategoryCode(), row);
        }

        int created = 0;
        int skipped = 0;
        for (String[] item : AssetCategorySeedData.ITEMS)
        {
            String code = item[0];
            String name = item[1];
            String parentCode = item[2];
            int sortOrder = Integer.parseInt(item[3]);

            AssetCategory existing = byCode.get(code);
            if (existing != null)
            {
                // 已存在的分类不覆盖管理员修改过的名称、状态和配置
                skipped++;
                continue;
            }

            AssetCategory parent = null;
            if (parentCode != null)
            {
                parent = byCode.get(parentCode);
                if (parent == null)
                {
                    throw new ServiceException("初始化顺序错误，父级分类不存在：" + parentCode);
                }
                if (DEL_FLAG_DELETED.equals(parent.getDelFlag()))
                {
                    throw new ServiceException("父级分类已被逻辑删除，请先恢复：" + parentCode);
                }
            }

            long id = IdWorker.getId();
            AssetCategory category = new AssetCategory();
            category.setId(id);
            category.setParentId(parent == null ? null : parent.getId());
            category.setCategoryCode(code);
            category.setCategoryName(name);
            category.setCategoryLevel(parent == null ? 1 : parent.getCategoryLevel() + 1);
            category.setCategoryPath((parent == null ? "/" : parent.getCategoryPath()) + id + "/");
            category.setIsLeaf(1);
            category.setSortOrder(sortOrder);
            category.setStatus(AssetCategoryConstants.STATUS_ENABLED);
            categoryMapper.insert(category);

            if (parent != null && !Integer.valueOf(0).equals(parent.getIsLeaf()))
            {
                parent.setIsLeaf(0);
                categoryMapper.updateById(parent);
            }
            byCode.put(code, category);
            created++;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("created", created);
        result.put("skipped", skipped);
        result.put("total", AssetCategorySeedData.ITEMS.length);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importNationalCategories()
    {
        List<AssetCategoryNationalData.Item> items = AssetCategoryNationalData.load();
        List<AssetCategory> existingRows = categoryMapper.selectAllIncludeDeleted();
        Map<String, AssetCategory> byCode = new LinkedHashMap<>();
        for (AssetCategory row : existingRows)
        {
            byCode.put(row.getCategoryCode(), row);
        }

        int created = 0;
        int skipped = 0;
        int depreciationCreated = 0;
        int notDepreciated = 0;
        // 同级序号：Excel 无排序列，按文件内出现顺序编1、2、3…
        Map<String, Integer> seqByParent = new LinkedHashMap<>();

        for (AssetCategoryNationalData.Item item : items)
        {
            if (byCode.containsKey(item.code()))
            {
                // 已存在的分类不覆盖管理员修改过的名称、状态和折旧配置
                skipped++;
                continue;
            }

            AssetCategory parent = null;
            int level = 1;
            if (item.parentCode() != null)
            {
                parent = byCode.get(item.parentCode());
                if (parent == null)
                {
                    throw new ServiceException("国标分类初始化顺序错误，父级不存在：" + item.parentCode());
                }
                if (DEL_FLAG_DELETED.equals(parent.getDelFlag()))
                {
                    throw new ServiceException("父级分类已被逻辑删除，请先恢复：" + item.parentCode());
                }
                level = parent.getCategoryLevel() + 1;
            }
            if (item.level() != level)
            {
                throw new ServiceException("国标分类层级不一致：" + item.code()
                        + "，文件中为" + item.level() + "级，父级下应为" + level + "级");
            }

            Integer sortOrder = seqByParent.merge(item.parentCode() == null ? "" : item.parentCode(), 1, Integer::sum);

            long id = IdWorker.getId();
            AssetCategory category = new AssetCategory();
            category.setId(id);
            category.setParentId(parent == null ? null : parent.getId());
            category.setCategoryCode(item.code());
            category.setNationalCode(item.nationalCode());
            category.setCategoryName(item.name());
            category.setCategoryLevel(level);
            category.setCategoryPath((parent == null ? "/" : parent.getCategoryPath()) + id + "/");
            category.setIsLeaf(1);
            category.setSortOrder(sortOrder);
            category.setStatus(AssetCategoryConstants.STATUS_ENABLED);
            // 政策依据写入备注，分类详情可直接看到折旧口径来源
            category.setRemark(item.policyNote());
            categoryMapper.insert(category);

            if (parent != null && !Integer.valueOf(0).equals(parent.getIsLeaf()))
            {
                parent.setIsLeaf(0);
                categoryMapper.updateById(parent);
            }
            byCode.put(item.code(), category);
            created++;

            if (item.hasDepreciation())
            {
                insertNationalDepreciation(category.getId(), item);
                depreciationCreated++;
            }
            else if (AssetCategoryNationalData.NOT_DEPRECIATED.equals(item.years()))
            {
                notDepreciated++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("created", created);
        result.put("skipped", skipped);
        result.put("total", items.size());
        result.put("depreciationCreated", depreciationCreated);
        result.put("notDepreciated", notDepreciated);
        return result;
    }

    /**
     * 写入国标行的默认折旧参数。
     * <p>残值率源表为小数（0.05），库内统一百分数形式（5.0000）；
     * 年折旧率保留 8 位小数（0.31666667）与 (1-残值率)/年限 口径对齐。</p>
     */
    private void insertNationalDepreciation(Long categoryId, AssetCategoryNationalData.Item item)
    {
        int years = Integer.parseInt(item.years());
        BigDecimal residualRate = new BigDecimal(item.residualRate())
                .multiply(BigDecimal.valueOf(100))
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal annualRate = new BigDecimal(item.annualRate()).setScale(8, RoundingMode.HALF_UP);

        AssetCategoryDepreciation rule = new AssetCategoryDepreciation();
        rule.setCategoryId(categoryId);
        rule.setDepreciationMethod(AssetCategoryConstants.DEFAULT_DEPRECIATION_METHOD);
        rule.setUsefulLifeMonths(years * 12);
        rule.setResidualRate(residualRate);
        rule.setAnnualDepreciationRate(annualRate);
        rule.setDepreciationStartRule(AssetCategoryConstants.DEFAULT_START_RULE);
        rule.setEnabled(1);
        rule.setRemark(item.policyNote());
        depreciationMapper.insert(rule);
    }

    @Override
    public AssetDepreciationPolicyVO selectDepreciationPolicy()
    {
        AssetDepreciationPolicyVO vo = new AssetDepreciationPolicyVO();
        for (String[] row : AssetDepreciationPolicy.CATEGORIES)
        {
            vo.getCategories().add(new AssetDepreciationPolicyVO.PolicyCategory(row[0], row[1], row[2], row[3]));
        }
        for (String[] row : AssetDepreciationPolicy.RULES)
        {
            vo.getRules().add(new AssetDepreciationPolicyVO.PolicyRule(row[0], row[1], row[2]));
        }
        vo.setSource("《企业所得税法实施条例》第59~60条、第67条、第98条；财税〔2012〕27号；国税发〔2009〕81号；财政部 税务总局公告2023年第37号");
        return vo;
    }

    /** 按 parent_id 分组组装树；selectableOnly=true 时非末级节点标记为 disabled */
    private List<AssetCategoryTreeVO> buildTree(List<AssetCategory> rows, boolean selectableOnly)
    {
        Map<Long, AssetCategoryTreeVO> nodes = new LinkedHashMap<>();
        for (AssetCategory row : rows)
        {
            AssetCategoryTreeVO node = new AssetCategoryTreeVO();
            node.setId(row.getId());
            node.setParentId(row.getParentId());
            node.setCategoryCode(row.getCategoryCode());
            node.setNationalCode(row.getNationalCode());
            node.setCategoryName(row.getCategoryName());
            node.setCategoryLevel(row.getCategoryLevel());
            node.setCategoryPath(row.getCategoryPath());
            node.setIsLeaf(row.getIsLeaf());
            node.setSortOrder(row.getSortOrder());
            node.setStatus(row.getStatus());
            node.setDescription(row.getDescription());
            node.setRemark(row.getRemark());
            node.setDisabled(selectableOnly && !Integer.valueOf(1).equals(row.getIsLeaf()));
            nodes.put(row.getId(), node);
        }

        List<AssetCategoryTreeVO> roots = new ArrayList<>();
        for (AssetCategory row : rows)
        {
            AssetCategoryTreeVO node = nodes.get(row.getId());
            AssetCategoryTreeVO parent = nodes.get(row.getParentId());
            if (parent == null)
            {
                roots.add(node);
            }
            else
            {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private AssetCategory requireCategory(Long id)
    {
        AssetCategory category = id == null ? null : categoryMapper.selectById(id);
        if (category == null)
        {
            throw new ServiceException("资产分类不存在或已删除：" + id);
        }
        return category;
    }

    private long countAssets(Long categoryId)
    {
        return assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfo>()
                .eq(AssetInfo::getCategoryId, categoryId));
    }

    private boolean isEnabled(AssetCategory category)
    {
        return Integer.valueOf(AssetCategoryConstants.STATUS_ENABLED).equals(category.getStatus());
    }

    private void validateStatusValue(Integer status)
    {
        if (status == null
                || (status != AssetCategoryConstants.STATUS_ENABLED
                        && status != AssetCategoryConstants.STATUS_DISABLED))
        {
            throw new ServiceException("状态值不合法：" + status);
        }
    }

    /** 停用前要求下级先停用；启用前要求上级已启用，保持分类树可用性 */
    private void validateStatusChange(AssetCategory category, Integer targetStatus)
    {
        if (targetStatus == AssetCategoryConstants.STATUS_DISABLED)
        {
            long enabledChildren = categoryMapper.selectCount(new LambdaQueryWrapper<AssetCategory>()
                    .eq(AssetCategory::getParentId, category.getId())
                    .eq(AssetCategory::getStatus, AssetCategoryConstants.STATUS_ENABLED));
            if (enabledChildren > 0)
            {
                throw new ServiceException("请先停用下级分类");
            }
        }
        else if (category.getParentId() != null)
        {
            AssetCategory parent = requireCategory(category.getParentId());
            if (!isEnabled(parent))
            {
                throw new ServiceException("请先启用上级分类：" + parent.getCategoryName());
            }
        }
    }

    /** 重新计算父节点末级标记；父节点不存在时静默返回 */
    private void refreshLeaf(Long parentId)
    {
        if (parentId == null)
        {
            return;
        }
        long children = categoryMapper.selectCount(new LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getParentId, parentId));
        AssetCategory patch = new AssetCategory();
        patch.setId(parentId);
        patch.setIsLeaf(children > 0 ? 0 : 1);
        categoryMapper.updateById(patch);
    }

    private AssetCategoryDepreciationVO toDepreciationVO(Long categoryId, AssetCategoryDepreciation rule)
    {
        AssetCategoryDepreciationVO vo = new AssetCategoryDepreciationVO();
        vo.setCategoryId(categoryId);
        if (rule == null)
        {
            // 未配置时给出方法/起算规则的占位值，但 configured=false，前端必须提示人工填写
            vo.setDepreciationMethod(AssetCategoryConstants.DEFAULT_DEPRECIATION_METHOD);
            vo.setDepreciationStartRule(AssetCategoryConstants.DEFAULT_START_RULE);
            vo.setEnabled(0);
            vo.setConfigured(false);
            return vo;
        }
        vo.setDepreciationMethod(rule.getDepreciationMethod());
        vo.setUsefulLifeMonths(rule.getUsefulLifeMonths());
        vo.setResidualRate(rule.getResidualRate());
        vo.setAnnualDepreciationRate(resolveAnnualRate(rule));
        vo.setDepreciationStartRule(rule.getDepreciationStartRule());
        vo.setEnabled(rule.getEnabled());
        vo.setRemark(rule.getRemark());
        boolean configured = Integer.valueOf(1).equals(rule.getEnabled())
                && StringUtils.isNotEmpty(rule.getDepreciationMethod())
                && rule.getUsefulLifeMonths() != null;
        vo.setConfigured(configured);
        return vo;
    }

    /**
     * 年折旧率：优先取库内值（国标导入时已写入）；管理员手工配置的规则库内为空，
     * 按年折旧率 = (1 - 残值率) / (年限/12) 现算一次，避免页面上出现空白。
     */
    private BigDecimal resolveAnnualRate(AssetCategoryDepreciation rule)
    {
        if (rule.getAnnualDepreciationRate() != null)
        {
            return rule.getAnnualDepreciationRate();
        }
        if (rule.getResidualRate() == null || rule.getUsefulLifeMonths() == null || rule.getUsefulLifeMonths() <= 0)
        {
            return null;
        }
        return AssetDepreciationRates.annualRate(rule.getResidualRate(), rule.getUsefulLifeMonths());
    }

    private String trimToNull(String value)
    {
        if (StringUtils.isEmpty(value))
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 自动生成分类编码：
     * - 一级分类：按 A~Z 取第一个未被使用的字母；
     * - 下级分类：上级编码 + 两位序号（01 起），序号取同级已有编码尾两位的最大值 +1。
     * <p>唯一索引 uk_asset_category_code 不区分 del_flag，取号必须包含已逻辑删除行；
     * 同一上级下并发建档时锁父行串行化取号。</p>
     */
    private String generateCategoryCode(AssetCategory parent)
    {
        if (parent == null)
        {
            for (char letter = 'A'; letter <= 'Z'; letter++)
            {
                String candidate = String.valueOf(letter);
                if (categoryMapper.countByCodeIncludeDeleted(candidate) == 0)
                {
                    return candidate;
                }
            }
            throw new ServiceException("一级分类编码 A-Z 已全部使用，请手工指定分类编码");
        }

        // 锁父行：同一上级下的并发新增串行取号，避免生成重复序号
        categoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .eq(AssetCategory::getId, parent.getId())
                .last("FOR UPDATE"));

        String prefix = parent.getCategoryCode();
        int maxSeq = 0;
        for (String childCode : categoryMapper.selectChildCodesIncludeDeleted(parent.getId()))
        {
            if (childCode == null || childCode.length() != prefix.length() + 2
                    || !childCode.startsWith(prefix))
            {
                continue;
            }
            String suffix = childCode.substring(prefix.length());
            if (suffix.matches("\\d{2}"))
            {
                maxSeq = Math.max(maxSeq, Integer.parseInt(suffix));
            }
        }
        if (maxSeq >= 99)
        {
            throw new ServiceException("上级分类「" + parent.getCategoryName()
                    + "」下的两位序号已用完，请手工指定分类编码");
        }
        return prefix + String.format("%02d", maxSeq + 1);
    }

    private String normalizeCode(String code, boolean required)
    {
        if (StringUtils.isEmpty(code))
        {
            if (required)
            {
                throw new ServiceException("分类编码不能为空");
            }
            return null;
        }
        String value = code.trim();
        if (!value.matches(AssetCategoryConstants.CATEGORY_CODE_PATTERN))
        {
            throw new ServiceException("分类编码必须以大写字母开头，仅允许大写字母、数字、下划线，长度1-50");
        }
        return value;
    }
}
