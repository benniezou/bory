package com.bory.gad.vendor.service;

import com.bory.gad.vendor.dto.VendorCreateRequest;
import com.bory.gad.vendor.dto.VendorUpdateRequest;

/**
 * 行政服务商档案写服务。
 *
 * <p>读接口在 {@link IVendorQueryService}：读写依赖不同
 * （写要供应商/地点/文件三个网关 + 分类 + 编号 + 幂等，读只要主档与两张关联表），
 * 合在一个接口里会让只读场景也被迫注入一堆外部端口。
 *
 * <p>实现类 {@code VendorServiceImpl} 只做校验与编排，
 * 事务在 {@code VendorTxService} 里——Spring 的 {@code @Transactional}
 * 对同类自调用无效，必须跨 Bean。
 *
 * <p>状态动作（启用/暂停/关闭）不放在本接口：动作要幂等键、版本前置条件、
 * 阻塞检查，混进 CRUD 会让每个方法都拖一串参数。动作接口单独定义。
 */
public interface IVendorService {

    /**
     * 新建，返回新档案 ID（String，避免前端精度丢失）。
     *
     * <p>必须做：公司写权限校验、供应商快照校验、分类解析、地点快照校验、
     * 附件分类校验、编号生成、幂等。
     *
     * @param idempotencyKey 幂等键，必填；同一次操作的重试必须传同一个键
     */
    String createInCompany(VendorCreateRequest request, String idempotencyKey);

    /**
     * 修改。version 必须与库中 version_no 相等，冲突时按「已被他人修改」拒绝。
     *
     * @param idempotencyKey 幂等键，必填
     */
    void updateInCompany(Long id, VendorUpdateRequest request, String idempotencyKey);
}
