package com.cqgc.samp.dto;

import lombok.Data;

/**
 * 文本型简单结果（部分接口只回单字段）。
 */
@Data
public class SimpleIdVO {

    private Long id;
    private String no;

    public SimpleIdVO() {
    }

    public SimpleIdVO(Long id, String no) {
        this.id = id;
        this.no = no;
    }
}
