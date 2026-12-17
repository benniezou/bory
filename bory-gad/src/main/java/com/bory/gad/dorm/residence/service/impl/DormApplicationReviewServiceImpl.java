package com.bory.gad.dorm.residence.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.dto.DormApplicationReviewQuery;
import com.bory.gad.dorm.residence.mapper.DormApplicationReviewMapper;
import com.bory.gad.dorm.residence.service.IDormApplicationReviewService;
import com.bory.gad.dorm.residence.vo.DormApplicationReviewVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 住宿申请审核记录查询：只读、按公司隔离。
 */
@Service
public class DormApplicationReviewServiceImpl implements IDormApplicationReviewService {

    private final DormApplicationReviewMapper reviewMapper;

    public DormApplicationReviewServiceImpl(DormApplicationReviewMapper reviewMapper) {
        this.reviewMapper = reviewMapper;
    }

    @Override
    public IPage<DormApplicationReviewVO> page(DormApplicationReviewQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormResidenceSupport.requireCompany(query.getCompanyId());
        long pageNum = DormResidenceSupport.pageNum(query.getPageNum());
        long pageSize = DormResidenceSupport.pageSize(query.getPageSize());
        Page<DormApplicationReview> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormApplicationReview>lambdaQuery()
                .eq(DormApplicationReview::getCompanyId, companyId)
                .eq(query.getApplicationId() != null, DormApplicationReview::getApplicationId,
                        query.getApplicationId())
                .eq(StringUtils.hasText(query.getReviewResult()), DormApplicationReview::getReviewResult,
                        DormResidenceSupport.normalizeOptionalOrNull(query.getReviewResult(),
                                DormResidenceConstants.REVIEW_RESULTS, "审核结果"))
                .eq(query.getReviewerId() != null, DormApplicationReview::getReviewerId,
                        query.getReviewerId())
                .orderByDesc(DormApplicationReview::getReviewedAt)
                .orderByDesc(DormApplicationReview::getId);
        IPage<DormApplicationReview> source = reviewMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormApplicationReviewVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<DormApplicationReview> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormApplicationReviewVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormResidenceSupport.requireCompany(companyId);
        Long reviewId = ValueFormats.requireId(id, "审核记录ID");
        DormApplicationReview review = reviewMapper.selectById(reviewId);
        if (review == null || !resolvedCompanyId.equals(review.getCompanyId())) {
            throw new ServiceException("审核记录不存在或无权访问");
        }
        return toVO(review);
    }

    private DormApplicationReviewVO toVO(DormApplicationReview review) {
        DormApplicationReviewVO vo = new DormApplicationReviewVO();
        vo.setId(ValueFormats.id(review.getId()));
        vo.setCompanyId(ValueFormats.id(review.getCompanyId()));
        vo.setApplicationId(ValueFormats.id(review.getApplicationId()));
        vo.setReviewResult(review.getReviewResult());
        vo.setReviewerId(ValueFormats.id(review.getReviewerId()));
        vo.setReviewComment(review.getReviewComment());
        vo.setReviewedAt(ValueFormats.dateTime(review.getReviewedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(review.getCreatedAt()));
        return vo;
    }
}
