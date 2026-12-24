package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 分类引用情况（停用/删除前的检查结果）。
 *
 * <p>这个结构本身就是「阻止原因」：`canDisable=false` 时 `reasons` 里逐条说明，
 * 前端直接弹窗展示，不需要自己拼文案。
 *
 * <p><b>它只是检查结果，不是许可</b>：真正的停用必须在事务里重新计数并加行锁，
 * 否则「查完没引用 → 另一个事务引用 → 停用」这个经典时序会放行非法停用。
 * 详见落地说明 §并发。
 */
public class VendorCategoryReferenceVO {

    private String categoryId;

    private String categoryName;

    private long childCount;

    private long enabledChildCount;

    private long referencedVendorCount;

    private boolean canDisable;

    private boolean canDelete;

    private List<String> reasons = new ArrayList<String>();

    public VendorCategoryReferenceVO() {
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public long getChildCount() {
        return childCount;
    }

    public void setChildCount(long childCount) {
        this.childCount = childCount;
    }

    public long getEnabledChildCount() {
        return enabledChildCount;
    }

    public void setEnabledChildCount(long enabledChildCount) {
        this.enabledChildCount = enabledChildCount;
    }

    public long getReferencedVendorCount() {
        return referencedVendorCount;
    }

    public void setReferencedVendorCount(long referencedVendorCount) {
        this.referencedVendorCount = referencedVendorCount;
    }

    public boolean isCanDisable() {
        return canDisable;
    }

    public void setCanDisable(boolean canDisable) {
        this.canDisable = canDisable;
    }

    public boolean isCanDelete() {
        return canDelete;
    }

    public void setCanDelete(boolean canDelete) {
        this.canDelete = canDelete;
    }

    public List<String> getReasons() {
        return reasons;
    }

    public void setReasons(List<String> reasons) {
        this.reasons = reasons == null ? new ArrayList<String>() : reasons;
    }
}
