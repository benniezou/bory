package com.bory.gad.vendor.gateway;

import java.util.List;
import java.util.Map;

/**
 * 合同最新状态查询端口。
 *
 * <p>合同状态属于合同模块，GAD 只读快照、不读合同表。
 *
 * <p><b>按服务商维度一次批量查</b>：详情页有 N 份合同引用，逐条查合同状态就是 N 次远程调用，
 * 页面必然超时。
 *
 * <p>*与规格稿的差异*：规格稿的 `ContractModuleQueryAdapter` 带 `moduleCode`，
 * 按模块分组查询。但本库 `gad_service_provider_contract_ref` 只有一个
 * `contract_id BIGINT`，没有模块列——BORY 的合同只有一套主档。
 * 强行保留 moduleCode 会让调用方传一个库里不存在的键。
 */
public interface ContractStatusGateway {

    /**
     * @param companyId   用于合同模块做数据权限校验
     * @param contractIds 合同 ID（去重后传入）
     * @return contractId → 最新状态码；查不到或无权查看的合同不出现在返回值里
     */
    Map<Long, String> getLatestStatuses(Long companyId, List<Long> contractIds);
}
