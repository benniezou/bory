
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocNodeData
implements Serializable {
    private String id;
    private String content;
    private String title;
    private boolean isLeaf;
    private boolean encoded;
    private String type;
    private boolean virtual;
    private boolean empty;
    private List<FolderNodeChildren> children;
    private int sequence;
    private boolean virtualRootNode;
    private boolean failed;
    private boolean leaf;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isLeaf() {
        return this.isLeaf;
    }

    public void setLeaf(boolean leaf) {
        this.isLeaf = leaf;
    }

    public boolean isEncoded() {
        return this.encoded;
    }

    public void setEncoded(boolean encoded) {
        this.encoded = encoded;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isVirtual() {
        return this.virtual;
    }

    public void setVirtual(boolean virtual) {
        this.virtual = virtual;
    }

    public boolean isEmpty() {
        return this.empty;
    }

    public void setEmpty(boolean empty) {
        this.empty = empty;
    }

    public List<FolderNodeChildren> getChildren() {
        return this.children;
    }

    public void setChildren(List<FolderNodeChildren> children) {
        this.children = children;
    }

    public int getSequence() {
        return this.sequence;
    }

    public void setSequence(int sequence) {
        this.sequence = sequence;
    }

    public boolean isVirtualRootNode() {
        return this.virtualRootNode;
    }

    public void setVirtualRootNode(boolean virtualRootNode) {
        this.virtualRootNode = virtualRootNode;
    }

    public boolean isFailed() {
        return this.failed;
    }

    public void setFailed(boolean failed) {
        this.failed = failed;
    }
}

