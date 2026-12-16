package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.domain.ItemCategory;
import com.bory.gad.purchase.dto.ItemCategoryUpsertRequest;
import com.bory.gad.purchase.mapper.ItemCategoryMapper;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.service.ItemCategoryService;
import com.bory.gad.purchase.vo.ItemCategoryVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 行政物品分类维护（02.1.1 §3，D01 最多五级）。
 *
 * <p>编码按层级串接（02 / 02.01 / 02.01.03），因此层级调整等于编码变化：
 * 已挂物品或有子分类的分类不允许改父节点（§3.2 规则 3 / IT-E13）。
 */
@Service
public class ItemCategoryServiceImpl implements ItemCategoryService {

    private final ItemCategoryMapper categoryMapper;

    private final ItemMapper itemMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public ItemCategoryServiceImpl(ItemCategoryMapper categoryMapper, ItemMapper itemMapper,
                                   CompanyScopeResolver companyScopeResolver) {
        this.categoryMapper = categoryMapper;
        this.itemMapper = itemMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public List<ItemCategoryVO> tree(Long companyId, String status) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        List<ItemCategory> all = categoryMapper.selectList(Wrappers.<ItemCategory>lambdaQuery()
                .eq(ItemCategory::getCompanyId, companyId)
                .eq(StringUtils.hasText(status), ItemCategory::getStatus, trim(status))
                .orderByAsc(ItemCategory::getCategoryLevel)
                .orderByAsc(ItemCategory::getSortOrder)
                .orderByAsc(ItemCategory::getCategoryCode));
        Map<Long, ItemCategoryVO> nodes = new LinkedHashMap<>();
        for (ItemCategory category : all) {
            nodes.put(category.getId(), toVO(category));
        }
        List<ItemCategoryVO> roots = new ArrayList<>();
        for (ItemCategoryVO node : nodes.values()) {
            ItemCategoryVO parent = node.getParentId() == null ? null : nodes.get(parseId(node.getParentId()));
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    public ItemCategoryVO detail(Long companyId, Long id) {
        return toVO(require(companyId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(ItemCategoryUpsertRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String name = requireText(request.getCategoryName(), "分类名称", 128);
        ItemCategory parent = null;
        int level = 1;
        if (request.getParentId() != null) {
            parent = require(companyId, request.getParentId());
            if (!"ACTIVE".equals(parent.getStatus())) {
                throw new ServiceException("父分类已停用，不能在其下新增");
            }
            level = (parent.getCategoryLevel() == null ? 1 : parent.getCategoryLevel()) + 1;
        }
        if (level > ItemRules.MAX_CATEGORY_LEVEL) {
            throw new ServiceException("分类最多五级，当前已达上限");
        }
        LocalDateTime now = LocalDateTime.now();
        ItemCategory entity = new ItemCategory();
        entity.setCompanyId(companyId);
        entity.setParentId(parent == null ? null : parent.getId());
        entity.setCategoryCode(nextCode(companyId, parent, level));
        entity.setCategoryName(name);
        entity.setCategoryPath(parent == null ? entity.getCategoryCode()
                : parent.getCategoryPath() + "/" + entity.getCategoryCode());
        entity.setCategoryLevel(level);
        entity.setSortOrder(request.getSortOrder() == null ? siblingCount(companyId, entity.getParentId()) + 1
                : request.getSortOrder());
        entity.setDescription(trimToNull(request.getDescription(), 500));
        entity.setStatus("ACTIVE");
        entity.setVersionNo(0);
        entity.setDelFlag("0");
        entity.setCreatedBy(operator.getOperatorId());
        entity.setCreatedAt(now);
        entity.setUpdatedBy(operator.getOperatorId());
        entity.setUpdatedAt(now);
        categoryMapper.insert(entity);
        return String.valueOf(entity.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ItemCategoryUpsertRequest request) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = request.getCompanyId();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ItemCategory current = require(companyId, request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), "行政物品分类");
        String name = requireText(request.getCategoryName(), "分类名称", 128);
        if (request.getParentId() != null && !Objects.equals(request.getParentId(), current.getParentId())) {
            long attached = itemMapper.countByCategory(companyId, current.getId());
            long children = categoryMapper.countChildren(companyId, current.getId());
            if (attached > 0 || children > 0) {
                throw new ServiceException("该分类已挂物品或已有子分类，不允许变更父节点（层级调整即编码变化）");
            }
            ItemCategory parent = require(companyId, request.getParentId());
            int level = (parent.getCategoryLevel() == null ? 1 : parent.getCategoryLevel()) + 1;
            if (level > ItemRules.MAX_CATEGORY_LEVEL) {
                throw new ServiceException("分类最多五级，当前已达上限");
            }
            ItemCategory patch = new ItemCategory();
            patch.setId(current.getId());
            patch.setCompanyId(companyId);
            patch.setVersionNo(request.getVersion());
            patch.setParentId(parent.getId());
            patch.setCategoryLevel(level);
            patch.setCategoryPath(parent.getCategoryPath() + "/" + current.getCategoryCode());
            patch.setCategoryName(name);
            patch.setDescription(trimToNull(request.getDescription(), 500));
            patch.setSortOrder(request.getSortOrder());
            patch.setUpdatedBy(operator.getOperatorId());
            patch.setUpdatedAt(LocalDateTime.now());
            int rows = categoryMapper.updateById(patch);
            OptimisticLockUtils.checkUpdated(rows, "行政物品分类");
            return;
        }
        ItemCategory patch = new ItemCategory();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(request.getVersion());
        patch.setCategoryName(name);
        patch.setDescription(trimToNull(request.getDescription(), 500));
        patch.setSortOrder(request.getSortOrder());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = categoryMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, "行政物品分类");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long companyId, Long id, String targetStatus, Integer version, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ItemCategory current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "行政物品分类");
        String target = requireText(targetStatus, "目标状态", 20);
        if (!"ACTIVE".equals(target) && !"DISABLED".equals(target)) {
            throw new ServiceException("分类状态仅支持 ACTIVE/DISABLED");
        }
        if (Objects.equals(current.getStatus(), target)) {
            return;
        }
        if ("DISABLED".equals(target) && countUsableInSubtree(companyId, current) > 0) {
            throw new ServiceException("该分类或其下级仍有在用物品，不能停用");
        }
        ItemCategory patch = new ItemCategory();
        patch.setId(current.getId());
        patch.setCompanyId(companyId);
        patch.setVersionNo(version);
        patch.setStatus(target);
        patch.setDescription(StringUtils.hasText(reason)
                ? trimToNull(current.getDescription() + " ｜" + reason.trim(), 500) : current.getDescription());
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = categoryMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, "行政物品分类");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, Long id) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        ItemCategory current = require(companyId, id);
        if (categoryMapper.countChildrenIncludeDeleted(companyId, id) > 0) {
            throw new ServiceException("该分类下仍有子分类，不能删除");
        }
        if (itemMapper.countByCategory(companyId, id) > 0) {
            throw new ServiceException("该分类下仍有物品，不能删除");
        }
        categoryMapper.deleteById(id);
    }

    /** 停用检查需覆盖整棵子树（§3.2 规则 4）。 */
    private long countUsableInSubtree(Long companyId, ItemCategory root) {
        List<ItemCategory> descendants = categoryMapper.selectList(Wrappers.<ItemCategory>lambdaQuery()
                .eq(ItemCategory::getCompanyId, companyId)
                .likeRight(ItemCategory::getCategoryPath, root.getCategoryPath() + "/")
                .select(ItemCategory::getId));
        long total = itemMapper.countByCategory(companyId, root.getId());
        for (ItemCategory child : descendants) {
            total += itemMapper.countByCategory(companyId, child.getId());
        }
        return total;
    }

    /** 层级串接编码：同级序号取现有子分类最大编号 + 1。 */
    private String nextCode(Long companyId, ItemCategory parent, int level) {
        String seq = String.format("%02d", siblingCount(companyId, parent == null ? null : parent.getId()) + 1);
        String code = parent == null ? seq : parent.getCategoryCode() + "." + seq;
        if (categoryMapper.countSameCode(code) > 0) {
            throw new ServiceException("分类编码 " + code + " 已存在，请刷新后重试");
        }
        return code;
    }

    private int siblingCount(Long companyId, Long parentId) {
        List<ItemCategory> siblings = categoryMapper.selectList(Wrappers.<ItemCategory>lambdaQuery()
                .eq(ItemCategory::getCompanyId, companyId)
                .isNull(parentId == null, ItemCategory::getParentId)
                .eq(parentId != null, ItemCategory::getParentId, parentId)
                .select(ItemCategory::getCategoryCode));
        return siblings.size();
    }

    private ItemCategory require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少分类ID");
        }
        ItemCategory category = categoryMapper.selectOne(Wrappers.<ItemCategory>lambdaQuery()
                .eq(ItemCategory::getId, id)
                .eq(ItemCategory::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (category == null) {
            throw new ServiceException("行政物品分类不存在或无权访问");
        }
        return category;
    }

    private ItemCategoryVO toVO(ItemCategory category) {
        ItemCategoryVO vo = new ItemCategoryVO();
        vo.setId(String.valueOf(category.getId()));
        vo.setCompanyId(String.valueOf(category.getCompanyId()));
        vo.setParentId(category.getParentId() == null ? null : String.valueOf(category.getParentId()));
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setCategoryPath(category.getCategoryPath());
        vo.setLevel(category.getCategoryLevel());
        vo.setSortOrder(category.getSortOrder());
        vo.setDescription(category.getDescription());
        vo.setStatus(category.getStatus());
        vo.setVersion(category.getVersionNo());
        vo.setItemCount(itemMapper.countByCategory(category.getCompanyId(), category.getId()));
        return vo;
    }

    private static Long parseId(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        String trimmed = trim(value);
        if (trimmed == null || trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }
}
