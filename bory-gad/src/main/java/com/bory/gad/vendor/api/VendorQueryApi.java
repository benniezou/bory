package com.bory.gad.vendor.api;

import java.util.List;

/**
 * 按供应商反查服务商的公开 API。
 *
 * <p>典型场景：供应商模块要展示「该供应商关联的行政服务商档案」，
 * 或合同模块按供应商找可关联的服务商档案。
 *
 * <p>同一供应商可以建多份档案（SP-D02 建议口径），按供应商返回全部未删除档案。
 */
public interface VendorQueryApi {

    /**
     * @return 该供应商的全部未删除档案（含已关闭，调用方自行按 status 过滤）
     */
    List<VendorReference> listBySupplier(String supplierId);
}
