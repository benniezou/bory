package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorContactRequest;
import com.bory.gad.visitor.dto.VisitorDataAccessQuery;
import com.bory.gad.visitor.dto.VisitorMergeRequest;
import com.bory.gad.visitor.dto.VisitorProfileQuery;
import com.bory.gad.visitor.dto.VisitorProfileUpdateRequest;
import com.bory.gad.visitor.dto.VisitorQualificationRequest;
import com.bory.gad.visitor.dto.VisitorQuickCreateRequest;
import com.bory.gad.visitor.vo.VisitorDataAccessLogVO;
import com.bory.gad.visitor.vo.VisitorIdentityVO;
import com.bory.gad.visitor.vo.VisitorOrganizationContactVO;
import com.bory.gad.visitor.vo.VisitorProfileDetailVO;
import com.bory.gad.visitor.vo.VisitorProfileVO;
import com.bory.gad.visitor.vo.VisitorQualificationVO;

import java.util.List;

/**
 * 访客档案读写编排（GAD-05.1 访客档案）。
 */
public interface VisitorProfileService {

    IPage<VisitorProfileVO> page(VisitorProfileQuery query);

    VisitorProfileDetailVO detail( Long id);

    /** 统一来访页快速新增访客档案（仅姓名必填，可选手机与主证件）。 */
    VisitorProfileVO quickCreate(VisitorQuickCreateRequest request);

    void update(Long id, VisitorProfileUpdateRequest request);

    void merge( Long id, Integer version, VisitorMergeRequest request);

    void remove( Long id, Integer version);

    List<VisitorIdentityVO> listIdentities( Long visitorId);

    String revealIdentity( Long visitorId, Long identityId, String reason);

    String revealMobile( Long visitorId, String reason);

    List<VisitorQualificationVO> listQualifications( Long visitorId);

    Long createQualification(Long visitorId, VisitorQualificationRequest request);

    void updateQualification(Long visitorId, Long qualificationId, VisitorQualificationRequest request);

    void removeQualification( Long visitorId, Long qualificationId, Integer version);

    List<VisitorOrganizationContactVO> listContacts( Long visitorId);

    Long createContact(Long visitorId, VisitorContactRequest request);

    void updateContact(Long visitorId, Long contactId, VisitorContactRequest request);

    void removeContact( Long visitorId, Long contactId, Integer version);

    IPage<VisitorDataAccessLogVO> pageDataAccess(VisitorDataAccessQuery query);
}
