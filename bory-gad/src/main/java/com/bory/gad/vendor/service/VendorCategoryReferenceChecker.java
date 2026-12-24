package com.bory.gad.vendor.service;

import com.bory.gad.vendor.mapper.VendorCategoryMapper;
import com.bory.gad.vendor.vo.VendorCategoryReferenceVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 分类引用检查器：停用/删除前的"能不能动"判断。
 *
 * <p><b>本类只负责查询与给出结论，不加锁、不开事务。</b>
 * 真正的停用必须在一个事务里重新计数并锁住分类行，
 * 否则「检查→别人引用→停用」这个时序会放行非法停用（CAT-018）。
 *
 * <p>当前策略是规格稿的**严格保护**初稿：有启用子分类或任一未删除服务商引用，就不允许停用。
 * 「父停用连带子停用」属于批量操作，需要先冻结规则（CAT-D08 尚为建议）。
 */
@Service
public class VendorCategoryReferenceChecker {

    private final VendorCategoryMapper categoryMapper;

    public VendorCategoryReferenceChecker(VendorCategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    public VendorCategoryReferenceVO check(Long categoryId) {
        VendorCategoryReferenceVO vo = new VendorCategoryReferenceVO();
        vo.setCategoryId(categoryId == null ? null : String.valueOf(categoryId));

        long childCount = categoryMapper.countChildren(categoryId);
        long enabledChildCount = categoryMapper.countEnabledChildren(categoryId);
        long providerCount = categoryMapper.countReferencedVendors(categoryId);

        vo.setChildCount(childCount);
        vo.setEnabledChildCount(enabledChildCount);
        vo.setReferencedVendorCount(providerCount);

        List<String> reasons = new ArrayList<String>();
        if (enabledChildCount > 0) {
            reasons.add("存在 " + enabledChildCount + " 个启用状态的子分类，不能停用");
        }
        if (providerCount > 0) {
            reasons.add("仍被 " + providerCount + " 份服务商档案引用，不能停用或删除");
        }
        if (childCount > 0) {
            reasons.add("存在 " + childCount + " 个子分类，不能删除");
        }

        vo.setCanDisable(enabledChildCount == 0L && providerCount == 0L);
        vo.setCanDelete(childCount == 0L && providerCount == 0L);
        vo.setReasons(reasons);
        return vo;
    }
}
