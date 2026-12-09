package com.arthur.roottools.validation;

import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Fixed probe that invokes the installed platform Content.main with its normal identity. */
public final class RootToolsHealthContentBurst {
    private static final String URI = "content://com.arthur.roottools.health";
    private static final String PLATFORM_MAIN = "com.android.commands.content.Content";
    private static final String PLATFORM_JAR_SHA =
            "ebf877c16a91468906ceb1f93b97cc0b3a127d0476a43b829247c384d602f44d";
    private static final int CALLS = 4;
    static final int MAX_JSON_BYTES = 128 * 1024;
    static final int MAX_STDOUT_BYTES = MAX_JSON_BYTES + 1024;
    static final int MAX_STDERR_BYTES = 32 * 1024;
    private static final String BUNDLE_PREFIX = "Result: Bundle[{json=";

    private RootToolsHealthContentBurst() {}

    /** Retains at most limit bytes even if platform code keeps printing after an error. */
    static final class BoundedCapture extends OutputStream {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final int limit;
        private boolean truncated;

        BoundedCapture(int limit) {
            if (limit <= 0 || limit > MAX_STDOUT_BYTES) {
                throw new IllegalArgumentException("INVALID_CAPTURE_LIMIT");
            }
            this.limit = limit;
        }

        @Override
        public synchronized void write(int value) {
            if (bytes.size() < limit) {
                bytes.write(value);
            } else {
                truncated = true;
            }
        }

        @Override
        public synchronized void write(byte[] value, int offset, int length) {
            if (offset < 0 || length < 0 || offset > value.length - length) {
                throw new IndexOutOfBoundsException();
            }
            int accepted = Math.min(length, limit - bytes.size());
            bytes.write(value, offset, accepted);
            truncated |= accepted < length;
        }

        synchronized int size() {
            return bytes.size();
        }

        synchronized boolean truncated() {
            return truncated;
        }

        synchronized String text() {
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void require(boolean condition, String code) {
        if (!condition) {
            throw new IllegalArgumentException(code);
        }
    }

    /** Pure framing gate, also exercised on the host without Android IPC. */
    static String wireJson(BoundedCapture stdout, BoundedCapture stderr) {
        require(!stdout.truncated(), "CONTENT_STDOUT_TRUNCATED");
        require(!stderr.truncated(), "CONTENT_STDERR_TRUNCATED");
        require(stderr.size() == 0, "CONTENT_STDERR_NOT_EMPTY");
        String text = stdout.text();
        if (text.endsWith("\r\n")) {
            text = text.substring(0, text.length() - 2);
        } else if (text.endsWith("\n")) {
            text = text.substring(0, text.length() - 1);
        }
        require(text.startsWith(BUNDLE_PREFIX) && text.endsWith("}]")
                && text.indexOf('\n') == -1 && text.indexOf('\r') == -1,
                "SINGLE_CONTENT_BUNDLE_REQUIRED");
        String wire = text.substring(BUNDLE_PREFIX.length(), text.length() - 2);
        require(wire.startsWith("{") && wire.endsWith("}")
                && wire.getBytes(StandardCharsets.UTF_8).length <= MAX_JSON_BYTES,
                "HEALTH_JSON_BOUND_OR_FRAME");
        return wire;
    }

    public static void main(String[] args) throws Exception {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        JSONObject report = new JSONObject();
        JSONArray calls = new JSONArray();
        int completed = 0;
        int exitCode = 1;
        String stage = "admission";
        report.put("schemaVersion", 1);
        report.put("kind", "ROOTTOOLS_HEALTH_CACHE_BURST");
        report.put("probeVersion", 2);
        report.put("callerUid", Process.myUid());
        report.put("runtimeSdk", Build.VERSION.SDK_INT);
        report.put("uri", URI);
        report.put("method", "snapshot");
        report.put("requestedCalls", CALLS);
        report.put("platformMain", PLATFORM_MAIN);
        report.put("platformJarSha256Expected", PLATFORM_JAR_SHA);
        report.put("startedElapsedRealtimeMs", SystemClock.elapsedRealtime());
        report.put("calls", calls);
        try {
            require(args.length == 0, "ARGUMENTS_NOT_ALLOWED");
            require(Process.myUid() == 0, "EXISTING_ROOT_REQUIRED");
            require(Build.VERSION.SDK_INT == 36, "OBSERVED_RUNTIME_SDK_REQUIRED");
            stage = "standard_content_entry";
            Method entry = Class.forName(PLATFORM_MAIN).getMethod("main", String[].class);
            require(Modifier.isPublic(entry.getModifiers()) && Modifier.isStatic(entry.getModifiers())
                    && entry.getReturnType() == Void.TYPE, "STANDARD_CONTENT_MAIN_REQUIRED");
            report.put("burstStartedElapsedRealtimeMs", SystemClock.elapsedRealtime());
            for (int index = 0; index < CALLS; index++) {
                stage = "snapshot_" + index;
                BoundedCapture stdout = new BoundedCapture(MAX_STDOUT_BYTES);
                BoundedCapture stderr = new BoundedCapture(MAX_STDERR_BYTES);
                PrintStream capturedOut = new PrintStream(stdout, false, "UTF-8");
                PrintStream capturedErr = new PrintStream(stderr, false, "UTF-8");
                JSONObject call = new JSONObject();
                call.put("ordinal", index);
                long started = SystemClock.elapsedRealtime();
                call.put("startedElapsedRealtimeMs", started);
                calls.put(call);
                try {
                    System.setOut(capturedOut);
                    System.setErr(capturedErr);
                    entry.invoke(null, (Object) new String[] {
                        "call", "--uri", URI, "--method", "snapshot"
                    });
                } finally {
                    long finished = SystemClock.elapsedRealtime();
                    capturedOut.flush();
                    capturedErr.flush();
                    System.setOut(originalOut);
                    System.setErr(originalErr);
                    call.put("finishedElapsedRealtimeMs", finished);
                    call.put("durationMs", finished - started);
                    call.put("standardContentStdout", stdout.text());
                    call.put("standardContentStderr", stderr.text());
                    call.put("stdoutTruncated", stdout.truncated());
                    call.put("stderrTruncated", stderr.truncated());
                    call.put("validHealthResponse", false);
                    capturedOut.close();
                    capturedErr.close();
                }
                require(call.getLong("finishedElapsedRealtimeMs") >= started, "ELAPSED_CLOCK_INVALID");
                String wire = wireJson(stdout, stderr);
                JSONTokener tokener = new JSONTokener(wire);
                Object parsed = tokener.nextValue();
                require(parsed instanceof JSONObject && tokener.nextClean() == 0,
                        "COMPLETE_HEALTH_JSON_REQUIRED");
                JSONObject sample = (JSONObject) parsed;
                require(sample.getInt("schemaVersion") == 1
                        && "roottools".equals(sample.getString("owner"))
                        && "com.arthur.roottools".equals(sample.getString("sourcePackage")),
                        "UNSUPPORTED_HEALTH_CONTRACT");
                call.put("wireJson", wire);
                call.put("validHealthResponse", true);
                completed++;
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
            report.put("failureCode", failure instanceof IllegalArgumentException
                    ? failure.getMessage() : "STANDARD_CONTENT_REJECTED_OR_FAILED");
            report.put("failureType", cause.getClass().getName());
        } finally {
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
        report.put("attemptedCalls", calls.length());
        report.put("completedCalls", completed);
        report.put("finishedElapsedRealtimeMs", SystemClock.elapsedRealtime());
        originalOut.println(report.toString());
        originalOut.flush();
        System.exit(exitCode);
    }
}
