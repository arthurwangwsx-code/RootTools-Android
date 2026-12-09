package com.arthur.roottools.validation;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fixed read-only engineering probe. It accepts no caller-selected operation. */
public final class RootToolsHealthCacheBurst {
    private static final String URI = "content://com.arthur.roottools.health";
    private static final int CALLS = 4;
    private static final int MAX_JSON_CHARS = 128 * 1024;

    private RootToolsHealthCacheBurst() {}

    private static final class ProbeFailure extends Exception {
        private static final long serialVersionUID = 1L;
        final String code;

        ProbeFailure(String code) {
            super(code);
            this.code = code;
        }
    }

    private static void require(boolean condition, String code) throws ProbeFailure {
        if (!condition) {
            throw new ProbeFailure(code);
        }
    }

    @SuppressWarnings("deprecation")
    private static Context systemContext() throws Exception {
        if (Looper.getMainLooper() == null) {
            Looper.prepareMainLooper();
        }
        Class<?> type = Class.forName("android.app.ActivityThread");
        Object thread = type.getMethod("currentActivityThread").invoke(null);
        if (thread == null) {
            thread = type.getMethod("systemMain").invoke(null);
        }
        return (Context) type.getMethod("getSystemContext").invoke(thread);
    }

    public static void main(String[] args) throws Exception {
        JSONObject report = new JSONObject();
        JSONArray calls = new JSONArray();
        long started = SystemClock.elapsedRealtime();
        String stage = "admission";
        int exitCode = 1;
        report.put("schemaVersion", 1);
        report.put("kind", "ROOTTOOLS_HEALTH_CACHE_BURST");
        report.put("probeVersion", 1);
        report.put("callerUid", Process.myUid());
        report.put("uri", URI);
        report.put("method", "snapshot");
        report.put("requestedCalls", CALLS);
        report.put("startedElapsedRealtimeMs", started);
        report.put("calls", calls);
        try {
            require(args.length == 0, "ARGUMENTS_NOT_ALLOWED");
            require(Process.myUid() == 0, "EXISTING_ROOT_REQUIRED");
            stage = "system_context";
            Context context = systemContext();
            require(context != null, "SYSTEM_CONTEXT_UNAVAILABLE");
            ContentResolver resolver = context.getContentResolver();
            require(resolver != null, "CONTENT_RESOLVER_UNAVAILABLE");
            Uri uri = Uri.parse(URI);
            report.put("burstStartedElapsedRealtimeMs", SystemClock.elapsedRealtime());
            for (int index = 0; index < CALLS; index++) {
                stage = "snapshot_" + index;
                long callStarted = SystemClock.elapsedRealtime();
                Bundle reply = resolver.call(uri, "snapshot", null, null);
                long callFinished = SystemClock.elapsedRealtime();
                require(callFinished >= callStarted, "ELAPSED_CLOCK_INVALID");
                require(reply != null && reply.size() == 1 && reply.containsKey("json"),
                        "UNSUPPORTED_BUNDLE");
                String wireJson = reply.getString("json");
                require(wireJson != null && !wireJson.isEmpty()
                        && wireJson.length() <= MAX_JSON_CHARS, "JSON_BOUND");
                require(wireJson.getBytes(StandardCharsets.UTF_8).length <= MAX_JSON_CHARS,
                        "JSON_UTF8_BOUND");
                JSONObject sample = new JSONObject(wireJson);
                require(sample.getInt("schemaVersion") == 1
                        && "roottools".equals(sample.getString("owner"))
                        && "com.arthur.roottools".equals(sample.getString("sourcePackage")),
                        "UNSUPPORTED_HEALTH_CONTRACT");
                JSONObject call = new JSONObject();
                call.put("ordinal", index);
                call.put("startedElapsedRealtimeMs", callStarted);
                call.put("finishedElapsedRealtimeMs", callFinished);
                call.put("durationMs", callFinished - callStarted);
                call.put("wireJson", wireJson);
                calls.put(call);
            }
            report.put("ok", true);
            report.put("cacheAcceptance", "REQUIRES_RECORDED_RESPONSE_REVIEW");
            exitCode = 0;
        } catch (Exception | LinkageError failure) {
            Throwable cause = failure;
            if (failure instanceof InvocationTargetException
                    && ((InvocationTargetException) failure).getCause() != null) {
                cause = ((InvocationTargetException) failure).getCause();
            }
            report.put("ok", false);
            report.put("failureStage", stage);
            report.put("failureCode", failure instanceof ProbeFailure
                    ? ((ProbeFailure) failure).code : "PLATFORM_CALL_REJECTED_OR_FAILED");
            report.put("failureType", cause.getClass().getName());
        }
        report.put("completedCalls", calls.length());
        report.put("finishedElapsedRealtimeMs", SystemClock.elapsedRealtime());
        // Keep the burst free of intermediate stdout, sleeps, file writes and helper processes.
        System.out.println(report.toString());
        System.out.flush();
        System.exit(exitCode);
    }
}
