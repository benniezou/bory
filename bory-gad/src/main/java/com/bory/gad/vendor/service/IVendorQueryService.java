package com.bory.gad.vendor.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.vendor.dto.VendorHistoryPageQuery;
import com.bory.gad.vendor.dto.VendorPageQuery;
import com.bory.gad.vendor.vo.VendorAttachmentVO;
import com.bory.gad.vendor.vo.VendorAvailableActionVO;
import com.bory.gad.vendor.vo.VendorBlockerQueryVO;
import com.bory.gad.vendor.vo.VendorContractVO;
import com.bory.gad.vendor.vo.VendorDetailVO;
import com.bory.gad.vendor.vo.VendorHistoryPageVO;
import com.bory.gad.vendor.vo.VendorHistoryVO;
import com.bory.gad.vendor.vo.VendorListVO;
import com.bory.gad.vendor.vo.VendorLocationVO;

import java.util.List;

/**
 * 服务商只读查询服务。
 *
 * <p>把读与写拆成两个接口，是因为写操作要幂等键、版本前置条件、跨模块校验，
 * 读操作只要「公司范围 + 状态校验」。混在一个接口里，每个读方法都会拖着写操作的依赖。
 *
 * <p>公司范围一律由服务端数据权限决定；请求里的 companyId 只是可选筛选，
 * 传了必须落在授权范围内，不传则按授权范围查（不是按全公司查）。
 * 详情必须显式给 companyId。
 *
 * <p><b>所有子资源接口都先校验主档可访问，再查子表</b>：
 * 否则换个 ID 就能读到别家公司的服务区域、附件、历史。
 */
public interface IVendorQueryService {

    /**
     * 分页查询。companyId 可选（传了先校验在权限范围内）；status 传了就必须是已知状态。
     */
    Page<VendorListVO> pageInCompany(VendorPageQuery query);

    /**
     * 详情。SQL 层同时限定 id + 公司范围 + 未删除，不做「先查再在 Java 里判断」。
     * 敏感字段按数据权限脱敏；供应商最新信息、合同最新状态在外部模块不可用时
     * 只标记不可用，不让整个详情失败。
     */
    VendorDetailVO getDetailInCompany(Long companyId, Long id);

    /** 服务区域（同时带建档快照与主地点标记）。 */
    List<VendorLocationVO> listLocationsInCompany(Long companyId, Long id);

    /** 附件列表。只返回「当前用户可预览」标志，不返回任何下载/预览地址。 */
    List<VendorAttachmentVO> listAttachmentsInCompany(Long companyId, Long id);

    /** 合同引用（快照 + 最新状态可用性）。 */
    List<VendorContractVO> listContractsInCompany(Long companyId, Long id);

    /**
     * 当前可执行动作。状态机 + 权限 + 前置检查三者共同决定 enabled，
     * 前端不得自行按状态推断按钮。
     */
    List<VendorAvailableActionVO> listAvailableActionsInCompany(Long companyId, Long id);

    /**
     * 指定动作的阻止原因。
     *
     * @param actionCode ACTIVATE / SUSPEND / CLOSE，必填
     */
    VendorBlockerQueryVO getBlockersInCompany(Long companyId, Long id, String actionCode);

    /** 操作历史分页（与状态历史独立分页，不合并）。 */
    VendorHistoryPageVO<VendorHistoryVO> pageOperationHistory(
            Long companyId, Long id, VendorHistoryPageQuery query);

    /** 状态历史分页。 */
    VendorHistoryPageVO<VendorHistoryVO> pageStatusHistory(
            Long companyId, Long id, VendorHistoryPageQuery query);
}
