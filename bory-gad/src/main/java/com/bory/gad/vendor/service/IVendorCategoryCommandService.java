package com.bory.gad.vendor.service;

import com.bory.gad.vendor.dto.VendorCategoryCreateRequest;
import com.bory.gad.vendor.dto.VendorCategoryMoveRequest;
import com.bory.gad.vendor.dto.VendorCategoryUpdateRequest;

/**
 * 分类写操作服务（权限 + 参数校验 + 冲突翻译）。
 *
 * <p>事务在 `VendorCategoryTxService`：应用服务自己开事务再调同类方法，
 * 注解会失效（自调用不走代理），这是本仓库已经踩过的坑（主档写服务同结构）。
 */
public interface IVendorCategoryCommandService {

    /** @return 新分类 ID（字符串口径） */
    String create(VendorCategoryCreateRequest request);

    void update(Long id, VendorCategoryUpdateRequest request);

    void move(Long id, VendorCategoryMoveRequest request);

    void enable(Long id, Integer version, String reason);

    void disable(Long id, Integer version, String reason);

    void delete(Long id, Integer version, String reason);
}
