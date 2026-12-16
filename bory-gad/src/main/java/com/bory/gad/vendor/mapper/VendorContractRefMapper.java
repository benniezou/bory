package com.bory.gad.vendor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vendor.domain.VendorContractRef;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 合同引用 Mapper。
 *
 * <p>只读为主：合同关系的真相在合同模块，本表是快照。
 * 本模块不主动写入，除非确认合同模块无法提供「按服务商反查合同」。
 */
@Mapper
public interface VendorContractRefMapper
        extends BaseMapper<VendorContractRef> {

    @Select("SELECT id, service_provider_id, contract_id, contract_no_snapshot, contract_name_snapshot, contract_status_snapshot, contract_start_date, contract_end_date, relation_status, snapshot_at, created_by, created_at, updated_by, updated_at FROM gad_service_provider_contract_ref "
            + "WHERE service_provider_id = #{providerId} "
            + "  AND relation_status <> 'REMOVED' "
            + "ORDER BY contract_end_date DESC, snapshot_at DESC, id DESC "
            + "LIMIT #{limit}")
    List<VendorContractRef> selectActiveByVendorId(
            @Param("providerId") Long providerId,
            @Param("limit") int limit);

    /**
     * 全部引用（含 ENDED / REMOVED），给「合同关联」审计视图用。
     *
     * <p>排序按快照时间倒序：同一合同多次快照时，最新的排在最前。
     */
    @Select("SELECT id, service_provider_id, contract_id, contract_no_snapshot, contract_name_snapshot, contract_status_snapshot, contract_start_date, contract_end_date, relation_status, snapshot_at, created_by, created_at, updated_by, updated_at FROM gad_service_provider_contract_ref "
            + "WHERE service_provider_id = #{providerId} "
            + "ORDER BY snapshot_at DESC, id DESC "
            + "LIMIT #{limit}")
    List<VendorContractRef> selectByVendorId(
            @Param("providerId") Long providerId,
            @Param("limit") int limit);

    /**
     * 本地合同引用里「未结束」的条数。
     *
     * <p><b>不能作为关闭服务商的最终依据</b>：本表是快照，
     * 合同是否真的到期/终止只有合同模块知道。关闭前必须调合同模块公开接口确认。
     */
    @Select("SELECT COUNT(*) FROM gad_service_provider_contract_ref "
            + "WHERE service_provider_id = #{providerId} "
            + "  AND relation_status = 'ACTIVE'")
    long countActiveContracts(@Param("providerId") Long providerId);
}
