package com.bory.gad.vendor.api;

import java.util.List;

/**
 * 按供应商反查服务商的公开 API。
 *
 * <p>典型场景：供应商模块要展示「该供应商在我司被哪些公司登记为行政服务商」，
 * 或合同模块按供应商找可关联的服务商档案。
 *
 * <p>必须带 companyId：同一供应商可以跨公司建多份档案（SP-D02 建议口径），
 * 不带公司会把其他公司的档案一起返回，属于越权读取。
 */
public interface VendorQueryApi {

    /**
     * @return 该公司下该供应商的全部未删除档案（含已关闭，调用方自行按 status 过滤）
     */
    List<VendorReference> listBySupplier(String supplierId, String companyId);
}
