package com.example.appchamsocbenhnhan.core.concurrent;
import android.os.Handler;
import android.os.Looper;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
public final class AppExecutors {
    public static final int POOL_SIZE = 4;
    private static final ExecutorService IO = Executors.newFixedThreadPool(
            POOL_SIZE, new ThreadFactory() {
                private final AtomicInteger n = new AtomicInteger(1);

                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "homecare-io-" + n.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                }
            });

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() {
    }
    public interface Job<T> {
        T run();
    }
    public static <T> void run(Job<T> job, Callback<T> callback) {
        IO.execute(() -> {
            Result<T> result;
            try {
                result = Result.ok(job.run());
            } catch (AppException e) {
                result = Result.fail(e);
            } catch (Throwable t) {
                result = Result.fail(new AppException(ErrorCode.UNEXPECTED,
                        "Đã xảy ra lỗi ngoài dự kiến. Vui lòng thử lại.", t));
            }
            final Result<T> finalResult = result;
            MAIN.post(() -> callback.onResult(finalResult));
        });
    }
    public static void runAsync(Runnable task) {
        IO.execute(task);
    }
    public static void onMain(Runnable task) {
        MAIN.post(task);
    }
}
