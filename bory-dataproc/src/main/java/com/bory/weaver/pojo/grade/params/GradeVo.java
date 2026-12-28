
package com.bory.weaver.pojo.grade.params;

import java.io.Serializable;

public class GradeVo
implements Serializable {
    private String accessToken;
    private Long gradeId;

    public GradeVo() {
    }

    public GradeVo(String accessToken, Long gradeId) {
        this.accessToken = accessToken;
        this.gradeId = gradeId;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public Long getGradeId() {
        return this.gradeId;
    }

    public void setGradeId(Long gradeId) {
        this.gradeId = gradeId;
    }
}

