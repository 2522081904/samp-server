package com.cqgc.samp.web.common;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * BFF 分页响应：{page, size, total, list}。
 * 前端只认这四个键，不要漏出 legacy 的 records/current。
 */
@Data
public class FrontPage<T> implements Serializable {

    private int page;
    private int size;
    private long total;
    private List<T> list;

    public FrontPage() {
        this.list = new ArrayList<>();
    }

    public FrontPage(List<T> list, long total, int page, int size) {
        this.list = list == null ? new ArrayList<>() : list;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> FrontPage<T> of(List<T> list, long total, int page, int size) {
        return new FrontPage<>(list, total, page, size);
    }
}
