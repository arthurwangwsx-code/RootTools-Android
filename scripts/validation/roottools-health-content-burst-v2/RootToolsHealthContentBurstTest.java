package com.arthur.roottools.validation;

import java.nio.charset.StandardCharsets;

/** Host-only tests of framing and bounded capture; no Android operation is invoked. */
public final class RootToolsHealthContentBurstTest {
    private static int assertions;

    private RootToolsHealthContentBurstTest() {}

    private static void check(boolean condition) {
        if (!condition) {
            throw new AssertionError("Host framing assertion failed");
        }
        assertions++;
    }

    private static RootToolsHealthContentBurst.BoundedCapture capture(String text, int limit) {
        RootToolsHealthContentBurst.BoundedCapture result =
                new RootToolsHealthContentBurst.BoundedCapture(limit);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        result.write(bytes, 0, bytes.length);
        return result;
    }

    private static String parse(String stdout, String stderr) {
        return RootToolsHealthContentBurst.wireJson(
                capture(stdout, RootToolsHealthContentBurst.MAX_STDOUT_BYTES),
                capture(stderr, RootToolsHealthContentBurst.MAX_STDERR_BYTES));
    }

    private static void reject(String code, String stdout, String stderr) {
        try {
            parse(stdout, stderr);
            throw new AssertionError("Expected rejection: " + code);
        } catch (IllegalArgumentException failure) {
            check(code.equals(failure.getMessage()));
        }
    }

    private static String bundle(String wire) {
        return "Result: Bundle[{json=" + wire + "}]\n";
    }

    private static String repeat(char value, int count) {
        char[] chars = new char[count];
        java.util.Arrays.fill(chars, value);
        return new String(chars);
    }

    public static void main(String[] args) {
        check("{}".equals(parse(bundle("{}"), "")));
        check("{\"值\":1}".equals(parse(bundle("{\"值\":1}"), "")));
        check("{}".equals(parse("Result: Bundle[{json={}}]\r\n", "")));
        String exact = "{\"x\":\"" + repeat('x', RootToolsHealthContentBurst.MAX_JSON_BYTES - 8) + "\"}";
        check(exact.getBytes(StandardCharsets.UTF_8).length == RootToolsHealthContentBurst.MAX_JSON_BYTES);
        check(exact.equals(parse(bundle(exact), "")));
        reject("HEALTH_JSON_BOUND_OR_FRAME", bundle(exact + " "), "");
        reject("HEALTH_JSON_BOUND_OR_FRAME", bundle(
                "{\"x\":\"" + repeat('x', RootToolsHealthContentBurst.MAX_JSON_BYTES - 7) + "\"}"), "");
        reject("SINGLE_CONTENT_BUNDLE_REQUIRED", "", "");
        reject("SINGLE_CONTENT_BUNDLE_REQUIRED", "Result: null\n", "");
        reject("SINGLE_CONTENT_BUNDLE_REQUIRED", bundle("{}") + bundle("{}"), "");
        reject("SINGLE_CONTENT_BUNDLE_REQUIRED", bundle("{}") + "\n", "");
        reject("CONTENT_STDERR_NOT_EMPTY", bundle("{}"), "Error while accessing provider\n");
        reject("CONTENT_STDOUT_TRUNCATED",
                repeat('x', RootToolsHealthContentBurst.MAX_STDOUT_BYTES + 1), "");
        reject("CONTENT_STDERR_TRUNCATED", bundle("{}"),
                repeat('x', RootToolsHealthContentBurst.MAX_STDERR_BYTES + 1));
        RootToolsHealthContentBurst.BoundedCapture bounded = capture("abcd", 4);
        check(bounded.size() == 4 && !bounded.truncated());
        bounded.write('e');
        check(bounded.size() == 4 && bounded.truncated() && "abcd".equals(bounded.text()));
        byte[] remaining = "fghij".getBytes(StandardCharsets.UTF_8);
        bounded.write(remaining, 0, remaining.length);
        check(bounded.size() == 4 && bounded.truncated() && "abcd".equals(bounded.text()));
        System.out.println("PASS_HOST_CAPTURE_FRAMING assertions=" + assertions
                + " androidCalls=0 platformMainInvocations=0");
    }
}
