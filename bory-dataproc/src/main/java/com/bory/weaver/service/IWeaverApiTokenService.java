package com.bory.weaver.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.weaver.domain.WeaverApiToken;

/**
 * 泛微接口令牌登记服务。
 *
 * <p>约定：查询无结果返回空集合或 null 而不是抛错；写操作全部走软删与手写乐观锁 CAS；
 * {@code code} 由服务层按 {@code corp_code:app_key} 派生，除此之外不加派生以外的逻辑。</p>
 *
 * <p>对外读接口（跨模块调用契约 01 第三节 weaver 行 + 任务书承诺）：{@code selectById}、
 * {@code selectByCode}。本轮不做对接与刷新，因此不提供 {@code selectBySystem}
 * ——本表没有 system 列，已登记为待裁定。</p>
 *
 * @author bory
 */
public interface IWeaverApiTokenService
{
    /** 分页查询，query 上的非空字段作等值条件，企业与应用标识走模糊 */
    IPage<WeaverApiToken> selectPage(IPage<WeaverApiToken> page, WeaverApiToken query);

    /** 按主键取单条，取不到返回 null */
    WeaverApiToken selectById(Long id);

    /** 按租户唯一标识（corp_code:app_key）取单条，取不到返回 null */
    WeaverApiToken selectByCode(String code);

    /** 新增，返回新主键 */
    Long insert(WeaverApiToken apiToken);

    /** 全量覆盖更新（乐观锁 CAS），返回影响行数 */
    int update(WeaverApiToken apiToken);

    /** 批量软删，返回删除条数 */
    int deleteWeaverApiTokenByIds(Long[] ids);
}
