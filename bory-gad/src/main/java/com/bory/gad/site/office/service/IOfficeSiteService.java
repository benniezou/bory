package com.bory.gad.site.office.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.site.office.dto.OfficeSiteActionRequest;
import com.bory.gad.site.office.dto.OfficeSiteCreateRequest;
import com.bory.gad.site.office.dto.OfficeSiteUpdateRequest;
import com.bory.gad.site.office.vo.OfficeSiteActionVO;
import com.bory.gad.site.office.vo.OfficeSiteDetailVO;
import com.bory.gad.site.office.vo.OfficeSiteHistoryVO;
import com.bory.gad.site.office.vo.OfficeSiteListVO;
import com.bory.gad.site.office.vo.OfficeSitePurposeOptionVO;

import java.util.List;

/**
 * 办公场所档案服务。
 *
 * <p>所有方法都显式接收 companyId：当前平台尚未确认 LoginUser 是否携带 companyId，
 * 不能假装能从 token 取公司。companyId 为空直接拒绝，跨公司校验由后续数据范围实现补齐。
 */
public interface IOfficeSiteService {

    Page<OfficeSiteListVO> pageInCompany(Long companyId, long pageNum, long pageSize,
                                         String keyword, String purposeCode, String status,
                                         Long locationId);

    OfficeSiteDetailVO getDetailInCompany(Long companyId, Long id);

    String createInCompany(OfficeSiteCreateRequest request);

    void updateInCompany(Long id, OfficeSiteUpdateRequest request);

    OfficeSiteActionVO activateInCompany(Long companyId, Long id, OfficeSiteActionRequest request);

    OfficeSiteActionVO suspendInCompany(Long companyId, Long id, OfficeSiteActionRequest request);

    OfficeSiteActionVO closeInCompany(Long companyId, Long id, OfficeSiteActionRequest request);

    List<String> availableActions(Long companyId, Long id);

    Page<OfficeSiteHistoryVO> historyInCompany(Long companyId, Long id, long pageNum, long pageSize);

    List<OfficeSitePurposeOptionVO> purposeOptions();
}
