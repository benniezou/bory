package com.bory.gad.affair.lostfound.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.lostfound.dto.LostFoundActionRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordUpsertRequest;
import com.bory.gad.affair.lostfound.vo.LostFoundClaimVO;
import com.bory.gad.affair.lostfound.vo.LostFoundRecordVO;

import java.util.List;

/** 失物招领服务（GAD-09.18 / 09.19）。 */
public interface ILostFoundService {

    IPage<LostFoundRecordVO> pageRecords(LostFoundRecordQuery query);

    LostFoundRecordVO recordDetail( Long id);

    String createRecord(LostFoundRecordUpsertRequest request, String rawKey);

    void updateRecord(LostFoundRecordUpsertRequest request, String rawKey);

    void storeRecord( Long id, LostFoundActionRequest request, String rawKey);

    void transferRecord( Long id, LostFoundActionRequest request, String rawKey);

    void destroyRecord( Long id, LostFoundActionRequest request, String rawKey);

    void closeRecord( Long id, LostFoundActionRequest request, String rawKey);

    IPage<LostFoundClaimVO> pageClaims(LostFoundClaimQuery query);

    LostFoundClaimVO claimDetail( Long claimId);

    List<LostFoundClaimVO> claimsByRecord( Long lostFoundId);

    String submitClaim(LostFoundClaimRequest request, String rawKey);

    void verifyClaim( Long claimId, String remark, String rawKey);

    void approveClaim( Long claimId, String comment, String rawKey);

    void rejectClaim( Long claimId, String reason, String rawKey);

    void deliverClaim( Long claimId, String remark, String rawKey);

    void confirmClaim( Long claimId, String rawKey);

    void cancelClaim( Long claimId, String reason, String rawKey);
}
