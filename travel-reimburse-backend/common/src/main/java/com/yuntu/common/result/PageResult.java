package com.yuntu.common.result;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分页结果
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private int code;
    private String message;
    private List<T> data;
    private long total;
    private long current;
    private long size;

    public PageResult() {
        this.code = 200;
        this.message = "操作成功";
    }

    public PageResult(List<T> data, long total, long current, long size) {
        this.code = 200;
        this.message = "操作成功";
        this.data = data;
        this.total = total;
        this.current = current;
        this.size = size;
    }

    public static <T> PageResult<T> ok(List<T> data, long total, long current, long size) {
        return new PageResult<>(data, total, current, size);
    }

    public static <T> PageResult<T> ok() {
        return new PageResult<>();
    }

    public static <T> PageResult<T> fail(String message) {
        PageResult<T> result = new PageResult<>();
        result.setCode(500);
        result.setMessage(message);
        return result;
    }
}
