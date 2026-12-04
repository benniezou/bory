
package com.bory.weaver.pojo.flow.params;

import com.bory.weaver.pojo.flow.params.vo.ShareSource;
import com.bory.weaver.pojo.flow.params.vo.ShareTarget;

import java.io.Serializable;
import java.util.List;

public class AddShareDto
implements Serializable {
    private boolean needWriteLog;
    private boolean needSendMsg;
    private List<ShareTarget> shareTargetList;
    private List<ShareSource> shareSourceList;

    public boolean isNeedWriteLog() {
        return this.needWriteLog;
    }

    public void setNeedWriteLog(boolean needWriteLog) {
        this.needWriteLog = needWriteLog;
    }

    public boolean isNeedSendMsg() {
        return this.needSendMsg;
    }

    public void setNeedSendMsg(boolean needSendMsg) {
        this.needSendMsg = needSendMsg;
    }

    public List<ShareTarget> getShareTargetList() {
        return this.shareTargetList;
    }

    public void setShareTargetList(List<ShareTarget> shareTargetList) {
        this.shareTargetList = shareTargetList;
    }

    public List<ShareSource> getShareSourceList() {
        return this.shareSourceList;
    }

    public void setShareSourceList(List<ShareSource> shareSourceList) {
        this.shareSourceList = shareSourceList;
    }
}

