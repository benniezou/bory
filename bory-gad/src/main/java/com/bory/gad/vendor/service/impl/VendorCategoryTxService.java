package com.bory.gad.vendor.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorCategoryConstants;
import com.bory.gad.vendor.constants.VendorCategoryRules;
import com.bory.gad.vendor.domain.VendorCategory;
import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.service.VendorCategoryAuditService;
import com.bory.gad.vendor.service.VendorCategoryOperator;
import com.bory.gad.vendor.service.VendorCategorySnapshot;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 分类写操作事务服务（GAD-BE-04.4.8.9）。
 *
 * <p><b>本类只做本地 SQL</b>：不加 @Transactional 的调用方负责权限与远程校验，
 * 这里一进来就在事务内，任何一步失败整批回滚。
 *
 * <p>三条铁律，全部用「先锁后判」实现，不用「先查后写」：
 * <ol>
 *   <li>写之前先 `SELECT ... FOR UPDATE` 锁分类行——否则并发的两次「同名校验」都会通过；</li>
 *   <li>移动时先锁整棵子树再改路径——否则并发移动会让路径与父子关系错位；</li>
 *   <li>改完要核对影响行数与锁定行数——0 行不是「没事发生」，是版本冲突或数据被别人改了。</li>
 * </ol>
 */
@Service
public class VendorCategoryTxService {

    private final VendorCategoryMapper categoryMapper;

    private final VendorCategoryAuditService auditService;

    public VendorCategoryTxService(VendorCategoryMapper categoryMapper,
                                               VendorCategoryAuditService auditService) {
        this.categoryMapper = categoryMapper;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------ 新增

    /**
     * 新增分类：锁父节点 → 校验层级/归属 → 编码与同名校验 → 插入 → 历史。
     *
     * <p>实体由调用方填好编码/名称/归属/排序/说明，本方法负责 id、path、level、审计列。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(VendorCategory entity,
                       Long parentId,
                       VendorCategoryOperator operator) {
        Long id = IdWorker.getId();
        VendorCategoryRules.validateCode(entity.getCategoryCode());
        VendorCategoryRules.validateName(entity.getCategoryName());

        int level = 1;
        String path = VendorCategoryRules.buildRootPath(id);

        if (parentId != null) {
            VendorCategory parent = categoryMapper.selectForUpdate(parentId);
            if (parent == null) {
                throw new ServiceException("父分类不存在或已删除");
            }
            if (!VendorCategoryConstants.isEnabled(parent.getEnabled())) {
                throw new ServiceException("父分类已停用，不能在其下新建分类");
            }
            assertSameScope(entity.getCompanyId(), parent.getCompanyId());
            level = levelOf(parent) + 1;
            VendorCategoryRules.validateLevel(level);
            path = VendorCategoryRules.buildChildPath(parent.getCategoryPath(), id);
        }

        assertCodeAvailable(entity.getCompanyId(), entity.getCategoryCode(), null);
        assertSiblingNameAvailable(entity.getCompanyId(), parentId, entity.getCategoryName(), null);

        entity.setId(id);
        entity.setParentId(parentId);
        entity.setCategoryPath(path);
        entity.setCategoryLevel(level);
        entity.setSortOrder(entity.getSortOrder() == null ? 0 : entity.getSortOrder());
        entity.setEnabled(VendorCategoryConstants.ENABLED);
        entity.setVersionNo(0);
        entity.setDelFlag("0");
        entity.setCreatedBy(operator.getOperatorId());

        if (categoryMapper.insertCategory(entity) != 1) {
            throw new ServiceException("分类创建失败");
        }

        auditService.record(id, VendorCategoryConstants.OPERATION_CREATE,
                "新建分类", null, VendorCategorySnapshot.of(entity), null, operator);
        return id;
    }

    // ------------------------------------------------------------ 修改

    /** 修改名称/排序/说明。编码与归属不可改：一改就是另一个分类。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long categoryId,
                       Integer expectedVersion,
                       String categoryName,
                       Integer sortOrder,
                       String description,
                       String reason,
                       VendorCategoryOperator operator) {
        VendorCategoryRules.validateName(categoryName);
        VendorCategory current = lockExisting(categoryId);
        assertVersion(current, expectedVersion);

        assertSiblingNameAvailable(current.getCompanyId(), current.getParentId(),
                categoryName, categoryId);

        VendorCategory update = new VendorCategory();
        update.setId(categoryId);
        update.setCategoryName(categoryName.trim());
        update.setSortOrder(sortOrder == null ? current.getSortOrder() : sortOrder);
        update.setDescription(description);
        update.setUpdatedBy(operator.getOperatorId());

        int affected = categoryMapper.updateCategoryWithVersion(update, expectedVersion);
        if (affected != 1) {
            throw new ServiceException("分类已被他人修改，请刷新后重试");
        }

        VendorCategory after = copyOf(current);
        after.setCategoryName(update.getCategoryName());
        after.setSortOrder(update.getSortOrder());
        auditService.record(categoryId, VendorCategoryConstants.OPERATION_UPDATE,
                "修改分类", VendorCategorySnapshot.of(current),
                VendorCategorySnapshot.of(after), reason, operator);
    }

    // ------------------------------------------------------------ 移动

    /**
     * 移动子树：锁源节点与目标父节点（按 ID 升序） → 锁全部后代（ORDER BY id） → 重写自身与后代路径 → 历史。
     *
     * <p>锁的两个层次都按主键升序取，理由是死锁与「锁顺序」强相关：
     * 并发 A→B 与 B→A 若各自先锁自己，就是交叉死锁；MySQL 会杀掉其中一个并回滚，
     * 前端看到的是偶发失败。后代用一条 {@code SELECT ... ORDER BY id ... FOR UPDATE} 整批锁，
     * 不再逐个节点按树序取锁，避免「同一子树两种顺序」。
     */
    @Transactional(rollbackFor = Exception.class)
    public void move(Long categoryId,
                     Long newParentId,
                     Integer expectedVersion,
                     String reason,
                     VendorCategoryOperator operator) {
        if (categoryId == null || categoryId <= 0L) {
            throw new ServiceException("分类ID不合法");
        }
        if (newParentId != null && newParentId.equals(categoryId)) {
            throw new ServiceException("不能把分类移动到自身下面");
        }

        // 取锁顺序必须确定：按 ID 升序。两个并发移动（A→B 与 B→A）如果各自「先锁自己再锁对方」，
        // 就是教科书式的交叉死锁；本方法上一版注释写了这条规则，代码却没照做。
        // 注意只对「源节点 + 目标父节点」排序，后代仍在两者之后按路径整批锁。
        boolean parentFirst = newParentId != null && newParentId < categoryId;
        VendorCategory current;
        VendorCategory newParent = null;
        if (parentFirst) {
            newParent = lockTargetParent(newParentId);
            current = lockExisting(categoryId);
        } else {
            current = lockExisting(categoryId);
            if (newParentId != null) {
                newParent = lockTargetParent(newParentId);
            }
        }
        assertVersion(current, expectedVersion);

        if (newParent != null) {
            if (!VendorCategoryConstants.isEnabled(newParent.getEnabled())) {
                throw new ServiceException("目标父分类已停用，不能移动到其下面");
            }
            assertSameScope(current.getCompanyId(), newParent.getCompanyId());
        }

        // 先锁后代，再算层级：先算后锁会让「算的时候没有、锁的时候多了一个」漏更新
        List<VendorCategory> descendants = lockDescendants(current.getCategoryPath());
        int subtreeMaxLevel = subtreeMaxLevel(current, descendants);

        String targetParentPath = newParent == null ? null : newParent.getCategoryPath();
        VendorCategoryRules.validateMove(current.getCategoryPath(),
                targetParentPath, subtreeMaxLevel);

        int newLevel = newParent == null ? 1 : levelOf(newParent) + 1;
        String newPath = newParent == null
                ? VendorCategoryRules.buildRootPath(categoryId)
                : VendorCategoryRules.buildChildPath(newParent.getCategoryPath(), categoryId);

        // 移动到新父节点下，可能与已有同级分类重名（唯一索引会拦，这里先给可读的错）
        assertSiblingNameAvailable(current.getCompanyId(), newParentId,
                current.getCategoryName(), categoryId);

        int moved = categoryMapper.moveCategoryWithVersion(categoryId, newParentId, newPath,
                newLevel, expectedVersion, operator.getOperatorId());
        if (moved != 1) {
            throw new ServiceException("分类已被他人移动或修改，请刷新后重试");
        }

        if (!descendants.isEmpty()) {
            int levelDiff = newLevel - levelOf(current);
            int updated = categoryMapper.updateDescendantPaths(current.getCategoryPath(), newPath,
                    levelDiff, operator.getOperatorId());
            if (updated != descendants.size()) {
                // 锁住 3 个后代却只更新了 2 行，说明有节点的路径不在这棵子树前缀下（脏数据），
                // 继续提交会留下一棵路径错位的树，必须整体回滚
                throw new ServiceException("后代分类路径更新数量不一致（锁定 "
                        + descendants.size() + " 行，更新 " + updated + " 行），事务回滚");
            }
        }

        auditService.record(categoryId, VendorCategoryConstants.OPERATION_MOVE,
                "移动分类",
                VendorCategorySnapshot.of(current),
                VendorCategorySnapshot.ofMoved(current, newPath, newLevel),
                reason, operator);
    }

    // ------------------------------------------------------------ 启停用

    /** 启用：父分类必须处于启用状态，否则会出现「启用节点挂在停用父节点下」的断链。 */
    @Transactional(rollbackFor = Exception.class)
    public void enable(Long categoryId,
                       Integer expectedVersion,
                       String reason,
                       VendorCategoryOperator operator) {
        VendorCategory current = lockExisting(categoryId);
        assertVersion(current, expectedVersion);
        if (VendorCategoryConstants.isEnabled(current.getEnabled())) {
            throw new ServiceException("分类已经是启用状态");
        }
        if (current.getParentId() != null) {
            VendorCategory parent = categoryMapper.selectForUpdate(current.getParentId());
            if (parent == null
                    || !VendorCategoryConstants.isEnabled(parent.getEnabled())) {
                throw new ServiceException("父分类不存在或已停用，不能启用当前分类");
            }
        }

        int affected = categoryMapper.updateStatusWithVersion(categoryId,
                VendorCategoryConstants.ENABLED, expectedVersion, operator.getOperatorId());
        if (affected != 1) {
            throw new ServiceException("分类启用失败，请刷新后重试");
        }

        auditService.record(categoryId, VendorCategoryConstants.OPERATION_ENABLE,
                "启用分类",
                VendorCategorySnapshot.of(current),
                VendorCategorySnapshot.of(statusCopy(current,
                        VendorCategoryConstants.ENABLED)),
                reason, operator);
    }

    /**
     * 停用：有启用子分类或仍有服务商引用时拒绝。
     *
     * <p>引用计数在**行锁之后**才做：先查后锁的窗口里，另一个事务正好插入一份引用它的档案，
     * 停用就会成功，产出一条失效引用。
     */
    @Transactional(rollbackFor = Exception.class)
    public void disable(Long categoryId,
                        Integer expectedVersion,
                        String reason,
                        VendorCategoryOperator operator) {
        VendorCategory current = lockExisting(categoryId);
        assertVersion(current, expectedVersion);
        if (!VendorCategoryConstants.isEnabled(current.getEnabled())) {
            throw new ServiceException("分类已经是停用状态");
        }
        long enabledChildren = categoryMapper.countEnabledChildren(categoryId);
        if (enabledChildren > 0) {
            throw new ServiceException("存在 " + enabledChildren + " 个启用状态的子分类，不能停用");
        }
        long referenced = categoryMapper.countReferencedVendors(categoryId);
        if (referenced > 0) {
            throw new ServiceException("仍有 " + referenced + " 份服务商档案引用该分类，不能停用");
        }

        int affected = categoryMapper.updateStatusWithVersion(categoryId,
                VendorCategoryConstants.DISABLED, expectedVersion, operator.getOperatorId());
        if (affected != 1) {
            throw new ServiceException("分类停用失败，请刷新后重试");
        }

        auditService.record(categoryId, VendorCategoryConstants.OPERATION_DISABLE,
                "停用分类",
                VendorCategorySnapshot.of(current),
                VendorCategorySnapshot.of(statusCopy(current,
                        VendorCategoryConstants.DISABLED)),
                reason, operator);
    }

    // ------------------------------------------------------------ 删除

    /**
     * 逻辑删除：必须先停用，且不能有任何子分类、不能有任何历史引用。
     *
     * <p>删除比停用更严格的原因：`gad_service_provider.category_id` 没有外键，
     * 删掉分类后历史档案的分类快照还在，但 `category_id` 会指向一条不存在的记录，
     * 详情页「点分类看详情」就会 404。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long categoryId,
                       Integer expectedVersion,
                       String reason,
                       VendorCategoryOperator operator) {
        VendorCategory current = lockExisting(categoryId);
        assertVersion(current, expectedVersion);
        if (VendorCategoryConstants.isEnabled(current.getEnabled())) {
            throw new ServiceException("必须先停用分类才能删除");
        }
        long children = categoryMapper.countChildren(categoryId);
        if (children > 0) {
            throw new ServiceException("存在 " + children + " 个子分类，不能删除");
        }
        long allReferences = categoryMapper.countAllReferencedVendors(categoryId);
        if (allReferences > 0) {
            throw new ServiceException("存在 " + allReferences
                    + " 条服务商历史引用（含已删除档案），不能删除分类");
        }

        int affected = categoryMapper.logicalDeleteWithVersion(categoryId, expectedVersion,
                operator.getOperatorId());
        if (affected != 1) {
            throw new ServiceException("分类删除失败，请刷新后重试");
        }

        auditService.record(categoryId, VendorCategoryConstants.OPERATION_DELETE,
                "删除分类",
                VendorCategorySnapshot.of(current), null, reason, operator);
    }

    // ------------------------------------------------------------ 内部

    private VendorCategory lockExisting(Long categoryId) {
        if (categoryId == null || categoryId <= 0L) {
            throw new ServiceException("分类ID不合法");
        }
        VendorCategory current = categoryMapper.selectForUpdate(categoryId);
        if (current == null) {
            throw new ServiceException("分类不存在或已删除");
        }
        return current;
    }

    /** 锁目标父节点；与 lockExisting 分开，是为了让报错能指明是「源」还是「目标父」不存在。 */
    private VendorCategory lockTargetParent(Long parentId) {
        VendorCategory parent = categoryMapper.selectForUpdate(parentId);
        if (parent == null) {
            throw new ServiceException("目标父分类不存在或已删除");
        }
        return parent;
    }

    private void assertVersion(VendorCategory current, Integer expectedVersion) {
        if (expectedVersion == null) {
            throw new ServiceException("缺少版本号，请刷新后重试");
        }
        if (!expectedVersion.equals(current.getVersionNo())) {
            throw new ServiceException("分类已被他人修改，请刷新后重试");
        }
    }

    private void assertSameScope(Long companyId, Long parentCompanyId) {
        if (companyId == null && parentCompanyId == null) {
            return;
        }
        if (companyId != null && companyId.equals(parentCompanyId)) {
            return;
        }
        throw new ServiceException("父分类与当前分类的归属不一致：集团分类与公司分类是两棵树，不能互相挂接");
    }

    private void assertCodeAvailable(Long companyId, String code, Long excludeId) {
        // 预检含已逻辑删除的行：唯一索引不含删除标记，编码永久不复用。
        // 只说「已存在」会让用户以为删掉的那个分类还占着位置是 bug，这里写明原因。
        if (categoryMapper.countSameCode(companyId, code.trim(), excludeId) > 0) {
            throw new ServiceException("分类编码已被占用：" + code
                    + "（含已删除的历史分类，编码一经使用永久不复用）");
        }
    }

    private void assertSiblingNameAvailable(Long companyId, Long parentId,
                                            String name, Long excludeId) {
        if (categoryMapper.countSiblingName(companyId, parentId, name.trim(), excludeId) > 0) {
            throw new ServiceException("同一父分类下已存在同名分类：" + name
                    + "（含已删除的历史分类，同级名称永久占用）");
        }
    }

    private List<VendorCategory> lockDescendants(String categoryPath) {
        if (categoryPath == null || categoryPath.isEmpty()) {
            return Collections.emptyList();
        }
        List<VendorCategory> descendants =
                categoryMapper.selectDescendantsForUpdate(categoryPath);
        return descendants == null ? Collections.<VendorCategory>emptyList() : descendants;
    }

    private int subtreeMaxLevel(VendorCategory current,
                                List<VendorCategory> descendants) {
        int max = levelOf(current);
        for (VendorCategory descendant : descendants) {
            max = Math.max(max, levelOf(descendant));
        }
        return max;
    }

    /**
     * 层级以 `category_level` 为准，缺失时回退按路径段数推。
     *
     * <p>不能只用路径推：路径是辅助列，历史上可能出现「路径对、层级错」的脏数据，
     * 而层级直接参与 5 级上限判断。
     */
    private int levelOf(VendorCategory category) {
        if (category.getCategoryLevel() != null && category.getCategoryLevel() > 0) {
            return category.getCategoryLevel();
        }
        return VendorCategoryRules.levelOfPath(category.getCategoryPath());
    }

    private VendorCategory copyOf(VendorCategory source) {
        VendorCategory copy = new VendorCategory();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setCategoryCode(source.getCategoryCode());
        copy.setCategoryName(source.getCategoryName());
        copy.setParentId(source.getParentId());
        copy.setCategoryPath(source.getCategoryPath());
        copy.setCategoryLevel(source.getCategoryLevel());
        copy.setSortOrder(source.getSortOrder());
        copy.setEnabled(source.getEnabled());
        return copy;
    }

    private VendorCategory statusCopy(VendorCategory source, Integer enabled) {
        VendorCategory copy = copyOf(source);
        copy.setEnabled(enabled);
        return copy;
    }
}
