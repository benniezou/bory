package com.bory.gad.vendor.gateway;

/**
 * 服务商编号生成端口。
 *
 * <p><b>不在这里实现序列算法</b>：BORY 已经有统一编码服务时，再写一套就是两套编号。
 * 实现应由统一编码服务提供（按公司隔离、并发安全、永不复用）。
 *
 * <p>没有实现时的降级：服务层用 {@code VendorConstants.PROVIDER_NO_PREFIX + 雪花ID}
 * 生成技术编号（与 gad_office_site 的 "OS" + 雪花 ID 同思路），
 * 保证 provider_no 的 NOT NULL + 全局唯一成立，但不承诺业务可读性。
 * 该降级必须写进落地说明，不能让业务以为编号是「按公司流水」。
 */
public interface VendorNoGenerator {

    /**
     * @param companyId 公司 ID，编号规则可能按公司分段
     * @return 全局唯一、永不复用的编号字符串
     */
    String nextNumber(Long companyId);
}
