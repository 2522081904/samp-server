package com.cqgc.samp.web.common;

/**
 * BFF 分页入参：从 query 的 page/size 解析。
 * page 默认 1（非法值也回 1），size 默认 10、上限 100。
 */
public final class PageArgs {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    private final int page;
    private final int size;

    public PageArgs(int page, int size) {
        this.page = page <= 0 ? DEFAULT_PAGE : page;
        int normalized = size <= 0 ? DEFAULT_SIZE : size;
        this.size = Math.min(normalized, MAX_SIZE);
    }

    public static PageArgs of(Integer page, Integer size) {
        return new PageArgs(page == null ? DEFAULT_PAGE : page, size == null ? DEFAULT_SIZE : size);
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    /** SQL LIMIT 偏移量 */
    public int getOffset() {
        return (page - 1) * size;
    }

    /** SQL LIMIT 行数，等价于 getSize() */
    public int getLimit() {
        return size;
    }
}
