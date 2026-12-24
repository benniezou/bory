package com.bory.gad.vendor.service;

import com.bory.gad.vendor.vo.VendorCategoryHistoryVO;
import com.bory.gad.vendor.vo.VendorCategoryReferenceVO;
import com.bory.gad.vendor.vo.VendorCategoryTreeVO;
import com.bory.gad.vendor.vo.VendorCategoryVO;

import java.util.List;

/**
 * 分类只读服务（GAD-BE-04.4.8.8）。
 *
 * <p>分类统一为 GROUP 归属，按 ID 直接读取。
 *
 * <p>写操作（新增/修改/移动/启停/删除）在 .8.9，不在本接口。
 */
public interface IVendorCategoryQueryService {

    /**
     * 分类树。一次查询 + 内存组装，节点数不影响 SQL 次数。
     *
     * @param onlyEnabled true 只取启用的分类（选分类用）
     */
    List<VendorCategoryTreeVO> listTree( boolean onlyEnabled);

    /** 扁平列表（表格视图，保留层级字段与路径）。 */
    List<VendorCategoryVO> listFlat( boolean onlyEnabled);

    /** 分类详情（含停用记录）。 */
    VendorCategoryVO getVisible( Long id);

    /** 引用与子分类情况：停用/删除前的检查结果（只读，不是许可）。 */
    VendorCategoryReferenceVO getReferences( Long id);

    /**
     * 分类操作历史（倒序）。
     *
     * @param limit 单次条数，服务端夹到 [1, HISTORY_MAX_PAGE_SIZE]
     */
    List<VendorCategoryHistoryVO> listHistory( Long id, Integer limit);
}
