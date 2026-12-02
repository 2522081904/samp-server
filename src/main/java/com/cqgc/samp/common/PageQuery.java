package com.cqgc.samp.common;

import lombok.Data;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 分页请求。current 从 1 开始，size 默认 10，上限 100。
 */
@Data
public class PageQuery {

    @Min(value = 1, message = "current 不能小于 1")
    private Integer current = 1;

    @Min(value = 1, message = "size 不能小于 1")
    private Integer size = 10;

    public int getCurrentSafe() {
        return current == null || current < 1 ? 1 : current;
    }

    public int getSizeSafe() {
        if (size == null || size < 1) {
            return 10;
        }
        return Math.min(size, 100);
    }

    public int getOffset() {
        return (getCurrentSafe() - 1) * getSizeSafe();
    }
}
