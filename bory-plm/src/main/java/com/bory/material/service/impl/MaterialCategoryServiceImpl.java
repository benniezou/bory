package com.bory.material.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialCategory;
import com.bory.material.domain.dto.MaterialCategoryAssignDTO;
import com.bory.material.domain.dto.MaterialCategoryNodeDTO;
import com.bory.material.domain.vo.MaterialCategoryTreeVO;
import com.bory.material.domain.vo.MaterialUncategorizedStatsVO;
import com.bory.material.mapper.MaterialCategoryMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialCategoryService;
import com.bory.system.mapper.DictDataMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 物料分类层级与未分类治理 Service 业务层处理（Q055 / BORY-12-0128）
 * <p>
 * 分类的存在性与名称仍以字典 erp_material_category 为准（material.category_id 存其 dict_code，
 * 0 为未分类占位，见 MaterialServiceImpl 写侧守卫口径），本服务新增 material_category 表承载层级：
 * 节点业务键 dict_code 唯一，物化路径 node_path 形如 /0/101/205/（段为 dict_code，同地点档案惯例），
 * 字典有值但未挂层级的分类在读取侧按一级节点出树——因此不预置任何业务分类数据也能得到完整分类全集，
 * 层级收敛动作（save/remove）只改结构、不改字典。
 * 写侧守卫：目标/父级必须是字典启用项；禁自挂、禁移入自身子孙（路径前缀判定）、
 * 层级深度封顶 {@value #MAX_NODE_LEVEL}、父级停用禁止挂入、有子节点禁止移除。
 * 未分类治理：统计端点按有效物料出未分类数量与占比，归类端点复用同一分类守卫批量落类。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Service
public class MaterialCategoryServiceImpl implements IMaterialCategoryService
{
    private static final Logger log = LoggerFactory.getLogger(MaterialCategoryServiceImpl.class);

    /** 物料分类字典（material.category_id 存其 dict_code） */
    private static final String DICT_MATERIAL_CATEGORY = "erp_material_category";

    /** 字典状态/节点状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 节点状态：停用 */
    private static final String STATUS_DISABLED = "1";

    /** 根父节点占位 */
    private static final Long ROOT_ID = 0L;

    /** 根路径前缀 */
    private static final String ROOT_PATH = "/0/";

    /** 未分类占位值（与 MaterialServiceImpl.UNCATEGORIZED 口径一致） */
    private static final Long UNCATEGORIZED = 0L;

    /** 分类树最大层级（深于此的业务口径需另行裁定，不在本单预置） */
    private static final int MAX_NODE_LEVEL = 4;

    @Autowired
    private MaterialCategoryMapper categoryMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private DictDataMapper dictDataMapper;

    @Override
    public List<MaterialCategoryTreeVO> selectCategoryTree()
    {
        Map<Long, Long> countByCategory = selectMaterialCountByCategory();
        Map<Long, MaterialCategory> nodeByCode = loadNodeMap();

        List<MaterialCategoryTreeVO> roots = new ArrayList<>();
        Map<Long, MaterialCategoryTreeVO> voByCode = new LinkedHashMap<>();
        for (DictData data : enabledDictCategories())
        {
            MaterialCategory node = nodeByCode.get(data.getDictCode());
            MaterialCategoryTreeVO vo = new MaterialCategoryTreeVO();
            vo.setValue(data.getDictCode());
            vo.setLabel(data.getDictLabel());
            vo.setDictValue(data.getDictValue());
            vo.setStructured(node != null);
            vo.setStatus(node != null ? node.getStatus() : STATUS_NORMAL);
            vo.setSortOrder(node != null && node.getSortOrder() != null ? node.getSortOrder() : 0);
            vo.setDirectCount(countByCategory.getOrDefault(data.getDictCode(), 0L));
            voByCode.put(data.getDictCode(), vo);
        }
        // 挂接父级：父不在分类全集内的（理论被写守卫拦截，读取侧兜底）按根处理
        for (MaterialCategoryTreeVO vo : voByCode.values())
        {
            MaterialCategory node = nodeByCode.get(vo.getValue());
            Long parent = node == null || node.getParentId() == null ? ROOT_ID : node.getParentId();
            if (parent <= UNCATEGORIZED || !voByCode.containsKey(parent) || parent.equals(vo.getValue()))
            {
                parent = ROOT_ID;
            }
            vo.setParentDictCode(parent);
            vo.setNodePath(node != null && StringUtils.isNotEmpty(node.getNodePath())
                    ? node.getNodePath() : defaultPath(vo.getValue()));
            vo.setNodeLevel(node != null && node.getNodeLevel() != null ? node.getNodeLevel() : 1);
            if (ROOT_ID.equals(parent))
            {
                roots.add(vo);
            }
            else
            {
                voByCode.get(parent).getChildren().add(vo);
            }
        }
        sortChildren(roots);
        roots.forEach(root -> rollup(root, 0));
        // 未分类（category_id=0/NULL）不是分类节点，统计口径统一见 selectUncategorizedStats
        return roots;
    }

    @Override
    public MaterialUncategorizedStatsVO selectUncategorizedStats()
    {
        Map<Long, Long> countByCategory = selectMaterialCountByCategory();
        long total = countByCategory.values().stream().mapToLong(Long::longValue).sum();
        long unclassified = unclassifiedOf(countByCategory);
        MaterialUncategorizedStatsVO vo = new MaterialUncategorizedStatsVO();
        vo.setTotalMaterials(total);
        vo.setUnclassifiedCount(unclassified);
        vo.setCategorizedCount(total - unclassified);
        vo.setUnclassifiedPercent(total == 0 ? 0D : Math.round(unclassified * 1000.0D / total) / 10.0D);
        vo.setActiveCategoryCount(enabledDictCategories().size());
        vo.setHierarchyNodeCount(categoryMapper.selectCount(new LambdaQueryWrapper<>()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveCategoryNode(MaterialCategoryNodeDTO dto)
    {
        if (dto == null || dto.getDictCode() == null || dto.getDictCode() <= UNCATEGORIZED)
        {
            throw new ServiceException("请选择要维护层级的物料分类");
        }
        Long dictCode = dto.getDictCode();
        Long parent = dto.getParentDictCode() == null ? ROOT_ID : dto.getParentDictCode();
        assertDictCategory(dictCode, "物料分类不存在或已停用，无法配置层级");
        if (parent <= UNCATEGORIZED)
        {
            parent = ROOT_ID;
        }
        if (parent.equals(dictCode))
        {
            throw new ServiceException("禁止将分类挂接到自身之下");
        }

        Map<Long, MaterialCategory> nodeByCode = loadNodeMap();
        MaterialCategory existing = nodeByCode.get(dictCode);
        String parentPath = ROOT_PATH;
        int parentLevel = 0;
        if (!ROOT_ID.equals(parent))
        {
            assertDictCategory(parent, "父级分类不存在或已停用");
            MaterialCategory parentNode = nodeByCode.get(parent);
            if (parentNode != null && STATUS_DISABLED.equals(parentNode.getStatus()))
            {
                throw new ServiceException("父级分类层级已停用，禁止挂入");
            }
            // 父级未挂层级时视为一级节点，路径按默认根路径推导
            parentPath = parentNode == null ? defaultPath(parent) : parentNode.getNodePath();
            parentLevel = parentNode == null ? 1 : parentNode.getNodeLevel();
        }

        int newLevel = parentLevel + 1;
        if (existing != null)
        {
            if (existing.getNodePath() != null && parentPath.startsWith(existing.getNodePath()))
            {
                throw new ServiceException("禁止将分类移动到自身的子孙节点之下");
            }
            int levelDelta = newLevel - existing.getNodeLevel();
            int maxDescendantLevel = maxDescendantLevel(nodeByCode, existing);
            if (maxDescendantLevel + levelDelta > MAX_NODE_LEVEL)
            {
                throw new ServiceException("分类层级最多 " + MAX_NODE_LEVEL + " 级，目标位置将使子树越界");
            }
        }
        else if (newLevel > MAX_NODE_LEVEL)
        {
            throw new ServiceException("分类层级最多 " + MAX_NODE_LEVEL + " 级");
        }

        String operator = currentOperator();
        String newPath = parentPath + dictCode + "/";
        if (existing == null)
        {
            MaterialCategory node = new MaterialCategory();
            node.setDictCode(dictCode);
            node.setParentId(parent);
            node.setNodePath(newPath);
            node.setNodeLevel(newLevel);
            node.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
            node.setStatus(STATUS_NORMAL);
            node.setRemark(StringUtils.trimToEmpty(dto.getReason()));
            node.setCreateBy(operator);
            node.setUpdateBy(operator);
            try
            {
                categoryMapper.insert(node);
            }
            catch (DuplicateKeyException e)
            {
                // 预检与 insert 之间有并发窗口：兜住 uk_dict_code 冲突，不外泄 SQL 原文
                throw new ServiceException("该分类已配置层级，请刷新后重试");
            }
            return node.getId();
        }

        String oldPath = existing.getNodePath();
        int levelDelta = newLevel - existing.getNodeLevel();
        existing.setParentId(parent);
        existing.setNodePath(newPath);
        existing.setNodeLevel(newLevel);
        if (dto.getSortOrder() != null)
        {
            existing.setSortOrder(dto.getSortOrder());
        }
        if (StringUtils.isNotEmpty(dto.getReason()))
        {
            existing.setRemark(dto.getReason().trim());
        }
        existing.setUpdateBy(operator);
        categoryMapper.updateById(existing);
        if (oldPath != null && !oldPath.equals(newPath))
        {
            // 当前节点子孙的物化路径、层级一次重算
            categoryMapper.updateDescendantPaths(oldPath, newPath, levelDelta, dictCode);
        }
        return existing.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int removeCategoryNode(Long dictCode)
    {
        if (dictCode == null || dictCode <= UNCATEGORIZED)
        {
            throw new ServiceException("请选择要移除层级的物料分类");
        }
        Map<Long, MaterialCategory> nodeByCode = loadNodeMap();
        MaterialCategory node = nodeByCode.get(dictCode);
        if (node == null)
        {
            throw new ServiceException("该分类尚未配置层级，无需移除");
        }
        long childCount = nodeByCode.values().stream()
                .filter(child -> dictCode.equals(child.getParentId()))
                .count();
        if (childCount > 0)
        {
            throw new ServiceException("该分类下存在子分类层级，禁止直接移除");
        }
        // 只回收层级关系；分类本体仍在字典中，物料挂接不受影响（回退为一级节点）
        return categoryMapper.deleteById(node.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int assignMaterials(MaterialCategoryAssignDTO dto)
    {
        if (dto == null || dto.getMaterialIds() == null || dto.getMaterialIds().isEmpty())
        {
            throw new ServiceException("请选择要归类的物料");
        }
        Long categoryId = dto.getCategoryId();
        if (categoryId == null || UNCATEGORIZED.equals(categoryId))
        {
            throw new ServiceException("目标分类不能为未分类");
        }
        // 与物料档案写侧守卫同口径：必须是字典 erp_material_category 启用中的项
        assertDictCategory(categoryId, "物料分类不合法，请从材料类别下拉中选择");

        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(dto.getMaterialIds()));
        List<Material> materials = materialMapper.selectByIds(ids);
        if (materials == null || materials.size() != ids.size())
        {
            Set<Long> found = materials == null ? Set.of()
                    : materials.stream().map(Material::getId).collect(Collectors.toSet());
            String missing = ids.stream().filter(id -> !found.contains(id))
                    .map(String::valueOf).collect(Collectors.joining("、"));
            throw new ServiceException("物料不存在或已删除：" + missing);
        }
        String operator = currentOperator();
        for (Material material : materials)
        {
            material.setCategoryId(categoryId);
            material.setUpdateBy(operator);
            materialMapper.updateById(material);
        }
        return materials.size();
    }

    /** 字典 erp_material_category 启用中的分类（按 dict_sort 升序，Mapper 已限定） */
    private List<DictData> enabledDictCategories()
    {
        List<DictData> dictData = dictDataMapper.selectDictDataByType(DICT_MATERIAL_CATEGORY);
        return dictData == null ? List.of() : dictData;
    }

    private void assertDictCategory(Long dictCode, String message)
    {
        DictData dictData = dictDataMapper.selectDictDataById(dictCode);
        if (dictData == null || !DICT_MATERIAL_CATEGORY.equals(dictData.getDictType())
                || !STATUS_NORMAL.equals(dictData.getStatus()))
        {
            throw new ServiceException(message);
        }
    }

    /** 按分类分组的有效物料数（逻辑删除条件由 @TableLogic 自动附加；key 0 = 未分类占位） */
    private Map<Long, Long> selectMaterialCountByCategory()
    {
        List<Map<String, Object>> rows = materialMapper.selectMaps(new QueryWrapper<Material>()
                .select("category_id AS categoryId", "COUNT(*) AS cnt")
                .groupBy("category_id"));
        Map<Long, Long> result = new LinkedHashMap<>();
        if (rows == null)
        {
            return result;
        }
        for (Map<String, Object> row : rows)
        {
            Object code = row.get("categoryId");
            Object cnt = row.get("cnt");
            Long key = code == null ? UNCATEGORIZED : ((Number) code).longValue();
            result.merge(key, cnt == null ? 0L : ((Number) cnt).longValue(), Long::sum);
        }
        return result;
    }

    private long unclassifiedOf(Map<Long, Long> countByCategory)
    {
        return countByCategory.getOrDefault(UNCATEGORIZED, 0L);
    }

    /** 全量有效层级行按 dict_code 建索引（层级表体量 = 分类数，一次取回足够） */
    private Map<Long, MaterialCategory> loadNodeMap()
    {
        Map<Long, MaterialCategory> nodeByCode = new LinkedHashMap<>();
        List<MaterialCategory> nodes = categoryMapper.selectList(new LambdaQueryWrapper<>());
        if (nodes != null)
        {
            for (MaterialCategory node : nodes)
            {
                if (node != null && node.getDictCode() != null)
                {
                    nodeByCode.putIfAbsent(node.getDictCode(), node);
                }
            }
        }
        return nodeByCode;
    }

    private static String defaultPath(Long dictCode)
    {
        return ROOT_PATH + dictCode + "/";
    }

    /** 子树（含自身）最深层级，用于移动前的越界守卫；在同一份节点索引上过滤 */
    private int maxDescendantLevel(Map<Long, MaterialCategory> nodeByCode, MaterialCategory node)
    {
        int max = node.getNodeLevel() == null ? 1 : node.getNodeLevel();
        for (MaterialCategory child : nodeByCode.values())
        {
            if (child.getNodePath() != null && node.getNodePath() != null
                    && child.getNodePath().startsWith(node.getNodePath())
                    && child.getNodeLevel() != null && child.getNodeLevel() > max)
            {
                max = child.getNodeLevel();
            }
        }
        return max;
    }

    private void sortChildren(List<MaterialCategoryTreeVO> nodes)
    {
        nodes.sort((a, b) ->
        {
            int bySort = Integer.compare(a.getSortOrder(), b.getSortOrder());
            return bySort != 0 ? bySort : Long.compare(a.getValue(), b.getValue());
        });
        for (MaterialCategoryTreeVO node : nodes)
        {
            sortChildren(node.getChildren());
        }
    }

    /** 后序汇总子树物料数，返回本节点 rollup */
    private long rollup(MaterialCategoryTreeVO node, int depth)
    {
        if (depth > MAX_NODE_LEVEL)
        {
            // 数据被绕过守卫改坏时的兜底，防环
            return node.getDirectCount();
        }
        long sum = node.getDirectCount() == null ? 0L : node.getDirectCount();
        for (MaterialCategoryTreeVO child : node.getChildren())
        {
            sum += rollup(child, depth + 1);
        }
        node.setRollupCount(sum);
        return sum;
    }

    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录账号失败，物料分类操作人回退为 SYSTEM", e);
            return "SYSTEM";
        }
    }
}
