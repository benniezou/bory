package com.bory.gad.vendor.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorCategoryConstants;
import com.bory.gad.vendor.constants.VendorCategoryPermissions;
import com.bory.gad.vendor.constants.VendorCategoryRules;
import com.bory.gad.vendor.domain.VendorCategory;
import com.bory.gad.vendor.dto.VendorCategoryCreateRequest;
import com.bory.gad.vendor.dto.VendorCategoryMoveRequest;
import com.bory.gad.vendor.dto.VendorCategoryUpdateRequest;
import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.service.IVendorCategoryCommandService;
import com.bory.gad.vendor.service.VendorCategoryOperator;
import com.bory.gad.vendor.service.VendorCategoryPermissionChecker;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 分类写操作实现。
 *
 * <p>分工：这里做「权限、参数、归属推导、唯一键冲突翻译」；事务与行锁在 TxService。
 *
 * <p>唯一性有两道防线，缺一不可：
 * <ul>
 *   <li>前置 `countSameCode` / `countSiblingName`：给出人能读懂的错，而不是 500；</li>
 *   <li>数据库唯一索引：并发下前面的检查会同时通过，只有索引能真正拦住第二个插入。
 *       冲突时抛 DuplicateKeyException，在 {@link #translateDuplicate} 里翻译成业务错误。</li>
 * </ul>
 */
@Service
public class VendorCategoryCommandServiceImpl
        implements IVendorCategoryCommandService {

    private final VendorCategoryMapper categoryMapper;

    private final VendorCategoryTxService txService;

    private final VendorCategoryPermissionChecker permissionChecker;

    public VendorCategoryCommandServiceImpl(
            VendorCategoryMapper categoryMapper,
            VendorCategoryTxService txService,
            VendorCategoryPermissionChecker permissionChecker) {
        this.categoryMapper = categoryMapper;
        this.txService = txService;
        this.permissionChecker = permissionChecker;
    }

    @Override
    public String create(VendorCategoryCreateRequest request) {
        if (request == null) {
            throw new ServiceException("新增分类请求不能为空");
        }
        Long companyId = normalizeOptionalId(request.getCompanyId());
        String scope = resolveScope(companyId, request.getScopeType());
        VendorCategoryRules.validateScope(scope, companyId);
        VendorCategoryRules.validateCode(request.getCategoryCode());
        VendorCategoryRules.validateName(request.getCategoryName());
        validateDescription(request.getDescription());

        permissionChecker.assertCanManage(companyId,
                VendorCategoryPermissions.ADD);
        VendorCategoryOperator operator = VendorCategoryOperator.current();

        VendorCategory entity = new VendorCategory();
        entity.setCompanyId(companyId);
        entity.setCategoryCode(request.getCategoryCode().trim());
        entity.setCategoryName(request.getCategoryName().trim());
        entity.setDescription(trimToNull(request.getDescription()));
        entity.setSortOrder(request.getSortOrder());

        try {
            return String.valueOf(txService.create(entity,
                    normalizeOptionalId(request.getParentId()), operator));
        } catch (DuplicateKeyException ex) {
            throw translateDuplicate(ex, "新增");
        }
    }

    @Override
    public void update(Long id, VendorCategoryUpdateRequest request) {
        if (request == null) {
            throw new ServiceException("修改分类请求不能为空");
        }
        if (request.getVersion() == null) {
            throw new ServiceException("缺少版本号，请刷新后重试");
        }
        VendorCategoryRules.validateName(request.getCategoryName());
        validateDescription(request.getDescription());

        VendorCategory current = requireExisting(id);
        permissionChecker.assertCanManage(current.getCompanyId(),
                VendorCategoryPermissions.EDIT);
        VendorCategoryOperator operator = VendorCategoryOperator.current();

        try {
            txService.update(id, request.getVersion(), request.getCategoryName(),
                    request.getSortOrder(), trimToNull(request.getDescription()),
                    request.getReason(), operator);
        } catch (DuplicateKeyException ex) {
            throw translateDuplicate(ex, "修改");
        }
    }

    @Override
    public void move(Long id, VendorCategoryMoveRequest request) {
        if (request == null) {
            throw new ServiceException("移动分类请求不能为空");
        }
        if (request.getVersion() == null) {
            throw new ServiceException("缺少版本号，请刷新后重试");
        }
        VendorCategory current = requireExisting(id);
        permissionChecker.assertCanManage(current.getCompanyId(),
                VendorCategoryPermissions.EDIT);
        VendorCategoryOperator operator = VendorCategoryOperator.current();

        try {
            txService.move(id, normalizeOptionalId(request.getNewParentId()),
                    request.getVersion(), request.getReason(), operator);
        } catch (DuplicateKeyException ex) {
            throw translateDuplicate(ex, "移动");
        }
    }

    @Override
    public void enable(Long id, Integer version, String reason) {
        VendorCategory current = requireExisting(id);
        permissionChecker.assertCanManage(current.getCompanyId(),
                VendorCategoryPermissions.ENABLE);
        txService.enable(id, version, reason, VendorCategoryOperator.current());
    }

    @Override
    public void disable(Long id, Integer version, String reason) {
        VendorCategory current = requireExisting(id);
        permissionChecker.assertCanManage(current.getCompanyId(),
                VendorCategoryPermissions.DISABLE);
        txService.disable(id, version, reason, VendorCategoryOperator.current());
    }

    @Override
    public void delete(Long id, Integer version, String reason) {
        VendorCategory current = requireExisting(id);
        permissionChecker.assertCanManage(current.getCompanyId(),
                VendorCategoryPermissions.DELETE);
        txService.delete(id, version, reason, VendorCategoryOperator.current());
    }

    // ------------------------------------------------------------ 内部

    /**
     * 归属不信任请求体：以 `companyId` 为准。
     *
     * <p>两者矛盾时直接拒绝而不是「以谁为准」地猜：前端传 COMPANY 但不带公司，
     * 或传 GROUP 却带公司，都说明调用方对模型理解有误，静默修正会掩盖真实 bug。
     */
    private String resolveScope(Long companyId, String scopeType) {
        String derived = VendorCategoryConstants.scopeOf(companyId);
        if (scopeType == null || scopeType.trim().isEmpty()) {
            return derived;
        }
        String provided = scopeType.trim().toUpperCase();
        if (!provided.equals(derived)) {
            throw new ServiceException("分类归属与公司不一致：scopeType=" + provided
                    + "，companyId=" + companyId + "（有公司即公司级，无公司即集团级）");
        }
        return derived;
    }

    private VendorCategory requireExisting(Long id) {
        if (id == null || id <= 0L) {
            throw new ServiceException("分类ID不合法");
        }
        VendorCategory current = categoryMapper.selectById(id);
        if (current == null) {
            throw new ServiceException("分类不存在或已删除");
        }
        return current;
    }

    private void validateDescription(String description) {
        if (description != null
                && description.trim().length() > VendorCategoryConstants.DESCRIPTION_MAX_LENGTH) {
            throw new ServiceException("分类说明超长，最多 "
                    + VendorCategoryConstants.DESCRIPTION_MAX_LENGTH + " 字符");
        }
    }

    private Long normalizeOptionalId(Long id) {
        if (id == null) {
            return null;
        }
        if (id <= 0L) {
            throw new ServiceException("ID必须大于0");
        }
        return id;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 唯一键冲突翻译。
     *
     * <p>按索引名区分「编码重复」和「同级名称重复」：两种错误的处理方式不同
     * （前者要换编码，后者要么改名要么换父节点），统一的「数据重复」提示没法指导用户。
     */
    private ServiceException translateDuplicate(DuplicateKeyException ex, String action) {
        String message = ex.getMessage() == null ? "" : ex.getMessage();
        if (message.contains("uk_gad_sp_category_parent_name")) {
            return new ServiceException("同一父分类下已存在同名分类，请修改名称后重试");
        }
        if (message.contains("uk_gad_sp_category_scope_code")) {
            return new ServiceException("分类编码已存在，请更换编码后重试");
        }
        return new ServiceException("分类" + action + "失败：编码或同级名称与已有分类重复");
    }
}
