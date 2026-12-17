package com.bory.gad.vehicle.operation.vo;

import java.util.List;

/** 公务用车申请详情出参（含审核记录列表，按 review_level 升序）。 */
public class VehicleApplicationDetailVO extends VehicleApplicationVO {

    private List<VehicleApplicationReviewVO> reviews;

    public List<VehicleApplicationReviewVO> getReviews() { return reviews; }
    public void setReviews(List<VehicleApplicationReviewVO> reviews) { this.reviews = reviews; }
}
