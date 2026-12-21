package com.scalesync.app.health;

import android.health.connect.HealthConnectException;
import android.os.OutcomeReceiver;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** Waits for what Health Connect answers. */
final class Answer<T> implements OutcomeReceiver<T, HealthConnectException>, Executor {
    static final String NO_ANSWER = "no answer";
    private final CountDownLatch done = new CountDownLatch(1);
    private volatile String err = NO_ANSWER;
    private volatile T result;

    @Override public void execute(Runnable r) { r.run(); }
    @Override public void onResult(T r) { result = r; err = null; done.countDown(); }
    @Override public void onError(HealthConnectException e) { err = "error " + e.getErrorCode() + " " + e.getMessage(); done.countDown(); }

    /** Null when it went well, or what went wrong. */
    String await() throws InterruptedException { done.await(20, TimeUnit.SECONDS); return err; }
    T result() { return result; }
}
