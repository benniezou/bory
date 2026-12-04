
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;

public class MainlineOperator
implements Serializable {
    private boolean admin;
    private Integer blogCount;
    private Integer fansCount;
    private Integer followCount;
    private Long id;
    private Integer loginCount;
    private Integer secLevel;
    private String username;
    private MainlineAvatar avatar;

    public boolean isAdmin() {
        return this.admin;
    }

    public void setAdmin(boolean admin) {
        this.admin = admin;
    }

    public Integer getBlogCount() {
        return this.blogCount;
    }

    public void setBlogCount(Integer blogCount) {
        this.blogCount = blogCount;
    }

    public Integer getFansCount() {
        return this.fansCount;
    }

    public void setFansCount(Integer fansCount) {
        this.fansCount = fansCount;
    }

    public Integer getFollowCount() {
        return this.followCount;
    }

    public void setFollowCount(Integer followCount) {
        this.followCount = followCount;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getLoginCount() {
        return this.loginCount;
    }

    public void setLoginCount(Integer loginCount) {
        this.loginCount = loginCount;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public String getUsername() {
        return this.username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public MainlineAvatar getAvatar() {
        return this.avatar;
    }

    public void setAvatar(MainlineAvatar avatar) {
        this.avatar = avatar;
    }
}

