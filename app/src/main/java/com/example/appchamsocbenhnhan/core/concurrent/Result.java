package com.example.appchamsocbenhnhan.core.concurrent;
import com.example.appchamsocbenhnhan.core.error.AppException;
public final class Result<T> {
    private final T data;
    private final AppException error;
    private Result(T data, AppException error) {
        this.data = data;
        this.error = error;
    }
    public static <T> Result<T> ok(T data) {
        return new Result<>(data, null);
    }
    public static <T> Result<T> fail(AppException e) {
        return new Result<>(null, e);
    }
    public boolean isOk() {
        return error == null;
    }
    public T data() {
        return data;
    }
    public AppException error() {
        return error;
    }
    public String message() {
        return error == null ? "" : error.getMessage();
    }
}
