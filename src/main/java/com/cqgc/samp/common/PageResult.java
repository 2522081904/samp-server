package com.cqgc.samp.common;

import lombok.Data;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页响应。字段与契约一致：records / total / current / size。
 */
@Data
public class PageResult<T> implements Serializable {

    private List<T> records;
    private Long total;
    private Integer current;
    private Integer size;

    public PageResult() {
        this.records = Collections.emptyList();
        this.total = 0L;
        this.current = 1;
        this.size = 10;
    }

    public PageResult(List<T> records, Long total, Integer current, Integer size) {
        this.records = records == null ? Collections.emptyList() : records;
        this.total = total == null ? 0L : total;
        this.current = current;
        this.size = size;
    }

    public static <T> PageResult<T> of(List<T> records, long total, PageQuery query) {
        return new PageResult<>(records, total, query.getCurrentSafe(), query.getSizeSafe());
    }
}
