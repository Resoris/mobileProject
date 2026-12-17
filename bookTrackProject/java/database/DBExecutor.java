package com.dmytro.booktrack;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class DBExecutor {

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private DBExecutor() {}

    public static <T> void execute(Callable<T> task, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            try {
                T result = task.call();
                MAIN.post(() -> callback.onSuccess(result));
            } catch (Exception e) {
                Log.e("DBExecutor", "Database task failed", e);
                MAIN.post(() -> callback.onError(e));
            }
        });
    }

    public static <T> void execute(Callable<T> task,
                                   Consumer<T> onSuccess,
                                   Consumer<Exception> onError) {
        execute(task, new Callback<T>() {
            @Override
            public void onSuccess(T result) {
                onSuccess.accept(result);
            }

            @Override
            public void onError(Exception e) {
                onError.accept(e);
            }
        });
    }
}
