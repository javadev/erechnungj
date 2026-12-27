/*
 * MIT License
 * Copyright (c) 2026 Valentyn Kolesnikov <0009-0003-9608-3364@orcid.org>
 *
 * Swing port of the "E-Rechnung" HTML application.
 * Requires Java 17+
 */
package com.github.underscore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.github.underscore.Json.JsonArray;
import com.github.underscore.Json.JsonObject;
import com.github.underscore.Json.JsonStringBuilder;
import com.github.underscore.Json.JsonStringBuilder.Step;
import com.github.underscore.Json.JsonValue;
import com.github.underscore.Json.ParseException;
import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.Test;

public class JsonTest {

    private static String write(Consumer<JsonStringBuilder> writer) {
        JsonStringBuilder builder = new JsonStringBuilder();
        writer.accept(builder);
        return builder.toString();
    }

    private static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            result.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return result;
    }

    private static void assertError(String json, String message) {
        ParseException e = assertThrows(json, ParseException.class, () -> Json.fromJson(json));
        assertTrue(json + " -> " + e.getMessage(), e.getMessage().startsWith(message + " at "));
    }

    private static void assertPosition(String json, String message, int offset, int line, int column) {
        ParseException e = assertThrows(json, ParseException.class, () -> Json.fromJson(json));
        assertEquals(message + " at " + line + ":" + column, e.getMessage());
        assertEquals(offset, e.getOffset());
        assertEquals(line, e.getLine());
        assertEquals(column, e.getColumn());
    }

    /* ---------- private constructors ---------- */

    @Test
    public void privateConstructors() throws Exception {
        for (Class<?> type :
                Arrays.asList(Json.class, JsonArray.class, JsonObject.class, JsonValue.class)) {
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            assertNotNull(constructor.newInstance());
        }
    }

    /* ---------- JsonStringBuilder ---------- */

    @Test
    public void stepIndents() {
        assertEquals(2, Step.TWO_SPACES.getIndent());
        assertEquals(3, Step.THREE_SPACES.getIndent());
        assertEquals(4, Step.FOUR_SPACES.getIndent());
        assertEquals(0, Step.COMPACT.getIndent());
        assertEquals(1, Step.TABS.getIndent());
        assertEquals(5, Step.values().length);
        assertSame(Step.TABS, Step.valueOf("TABS"));
    }

    @Test
    public void stringBuilder() {
        JsonStringBuilder builder = new JsonStringBuilder();
        assertSame(Step.TWO_SPACES, builder.getIdentStep());
        builder.append('a').append("bc").newLine().incIndent().fillSpaces().append('d');
        builder.decIndent().fillSpaces().append('e');
        assertEquals("abc\n  de", builder.toString());
    }

    @Test
    public void stringBuilderIgnoresNegativeIndent() {
        assertEquals("x", new JsonStringBuilder().decIndent().fillSpaces().append('x').toString());
    }

    @Test
    public void allIndentSteps() {
        Map<String, Object> value = map("a", Arrays.asList(1, 2));
        assertEquals("{\n  \"a\": [\n    1,\n    2\n  ]\n}", Json.toJson(value));
        assertEquals("{\n   \"a\": [\n      1,\n      2\n   ]\n}", Json.toJson(value, Step.THREE_SPACES));
        assertEquals("{\n    \"a\": [\n        1,\n        2\n    ]\n}", Json.toJson(value, Step.FOUR_SPACES));
        assertEquals("{\n\t\"a\": [\n\t\t1,\n\t\t2\n\t]\n}", Json.toJson(value, Step.TABS));
        assertEquals("{\"a\":[1,2]}", Json.toJson(value, Step.COMPACT));
    }

    /* ---------- writing collections and maps ---------- */

    @Test
    public void writesCollections() {
        assertEquals("null", Json.toJson((Collection<?>) null));
        assertEquals("[\n]", Json.toJson(Collections.emptyList()));
        assertEquals("[]", Json.toJson(Collections.emptyList(), Step.COMPACT));
        assertEquals("[\n  1\n]", Json.toJson(Collections.singletonList(1)));
        assertEquals("[\n  1,\n  \"b\"\n]", Json.toJson(Arrays.asList(1, "b")));
    }

    @Test
    public void writesMaps() {
        assertEquals("null", Json.toJson((Map<?, ?>) null));
        assertEquals("{\n}", Json.toJson(Collections.emptyMap()));
        assertEquals("{}", Json.toJson(Collections.emptyMap(), Step.COMPACT));
        assertEquals("{\n  \"a\": 1,\n  \"b\": null\n}", Json.toJson(map("a", 1, "b", null)));
        assertEquals("{\"a\\\"b\":1}", Json.toJson(map("a\"b", 1), Step.COMPACT));
        assertEquals("{\"1\":2}", Json.toJson(Collections.singletonMap(1, 2), Step.COMPACT));
        assertEquals("{\"null\":2}", Json.toJson(Collections.singletonMap(null, 2), Step.COMPACT));
    }

    /* ---------- writing arrays ---------- */

    @Test
    public void writesNullArrays() {
        assertEquals("null", write(b -> JsonArray.writeJson((byte[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((short[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((int[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((long[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((float[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((double[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((boolean[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((char[]) null, b)));
        assertEquals("null", write(b -> JsonArray.writeJson((Object[]) null, b)));
    }

    @Test
    public void writesEmptyArrays() {
        assertEquals("[]", write(b -> JsonArray.writeJson(new byte[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new short[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new int[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new long[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new float[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new double[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new boolean[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new char[0], b)));
        assertEquals("[]", write(b -> JsonArray.writeJson(new Object[0], b)));
    }

    @Test
    public void writesFilledArrays() {
        String integers = "[\n  1,\n  2\n]";
        String decimals = "[\n  1.5,\n  2.5\n]";
        assertEquals(integers, write(b -> JsonArray.writeJson(new byte[] {1, 2}, b)));
        assertEquals(integers, write(b -> JsonArray.writeJson(new short[] {1, 2}, b)));
        assertEquals(integers, write(b -> JsonArray.writeJson(new int[] {1, 2}, b)));
        assertEquals(integers, write(b -> JsonArray.writeJson(new long[] {1, 2}, b)));
        assertEquals(decimals, write(b -> JsonArray.writeJson(new float[] {1.5f, 2.5f}, b)));
        assertEquals(decimals, write(b -> JsonArray.writeJson(new double[] {1.5, 2.5}, b)));
        assertEquals("[\n  true,\n  false\n]",
                write(b -> JsonArray.writeJson(new boolean[] {true, false}, b)));
        assertEquals("[\n  \"a\",\n  \"b\"\n]",
                write(b -> JsonArray.writeJson(new char[] {'a', 'b'}, b)));
        assertEquals("[\n  \"a\",\n  null\n]",
                write(b -> JsonArray.writeJson(new Object[] {"a", null}, b)));
    }

    /* ---------- writing values ---------- */

    @Test
    public void writesEveryValueType() {
        List<Object> values = new ArrayList<>();
        values.add(null);
        values.add("s");
        values.add(1.5d);
        values.add(1.5f);
        values.add(1);
        values.add(new BigDecimal("1.50"));
        values.add(true);
        values.add(map("k", 1));
        values.add(Arrays.asList(1, 2));
        values.add(new byte[] {1});
        values.add(new short[] {2});
        values.add(new int[] {3});
        values.add(new long[] {4});
        values.add(new float[] {5f});
        values.add(new double[] {6d});
        values.add(new boolean[] {true});
        values.add(new char[] {'c'});
        values.add(new Object[] {"o"});
        values.add(new StringBuilder("x\"y"));
        assertEquals("[null,\"s\",1.5,1.5,1,1.50,true,{\"k\":1},[1,2],[1],[2],[3],[4],[5.0],[6.0],"
                + "[true],[\"c\"],[\"o\"],\"x\\\"y\"]", Json.toJson(values, Step.COMPACT));
    }

    @Test
    public void writesNonFiniteNumbersAsNull() {
        List<Object> values = Arrays.asList(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
                Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY);
        assertEquals("[null,null,null,null,null,null]", Json.toJson(values, Step.COMPACT));
    }

    @Test
    public void escapesStrings() {
        assertNull(JsonValue.escape(null));
        assertEquals("", JsonValue.escape(""));
        assertEquals("abc/~", JsonValue.escape("abc/~"));
        assertEquals("\\\"\\\\\\b\\f\\n\\r\\t", JsonValue.escape("\"\\\b\f\n\r\t"));
        assertEquals("\u20AC", JsonValue.escape("\u20AC"));
    }

    @Test
    public void escapesControlAndSpecialRanges() {
        assertEquals("\\u0001\\u001F", JsonValue.escape("\u0001\u001F"));
        assertEquals("\\u007F\\u009F", JsonValue.escape("\u007F\u009F"));
        assertEquals("\\u2000\\u20FF", JsonValue.escape("\u2000\u20FF"));
        assertEquals("\u00A0\u1FFF\u2100", JsonValue.escape("\u00A0\u1FFF\u2100"));
    }

    /* ---------- parsing ---------- */

    @Test
    public void parsesLiterals() {
        assertNull(Json.fromJson("null"));
        assertEquals(Boolean.TRUE, Json.fromJson("true"));
        assertEquals(Boolean.FALSE, Json.fromJson(" \t\r\nfalse \t\r\n"));
    }

    @Test
    public void parsesIntegers() {
        for (String digit : "0,1,2,3,4,5,6,7,8,9".split(",")) {
            assertEquals(Long.valueOf(digit), Json.fromJson(digit));
        }
        assertEquals(Long.valueOf(-120), Json.fromJson("-120"));
        assertEquals(Long.valueOf(0), Json.fromJson("-0"));
        assertEquals(Long.valueOf(Long.MAX_VALUE), Json.fromJson("9223372036854775807"));
        assertEquals(new BigInteger("12345678901234567890"), Json.fromJson("12345678901234567890"));
    }

    @Test
    public void parsesDecimals() {
        assertEquals(Double.valueOf(1.5), Json.fromJson("1.5"));
        assertEquals(Double.valueOf(1.25), Json.fromJson("1.25"));
        assertEquals(Double.valueOf(1), Json.fromJson("1.0"));
        assertEquals(new BigDecimal("1.50"), Json.fromJson("1.50"));
        assertEquals(new BigDecimal("1234567.891"), Json.fromJson("1234567.891"));
    }

    @Test
    public void parsesExponents() {
        assertEquals(Double.valueOf(100), Json.fromJson("1e2"));
        assertEquals(Double.valueOf(100), Json.fromJson("1E+2"));
        assertEquals(Double.valueOf(0.015), Json.fromJson("1.5e-2"));
    }

    @Test
    public void parsesStrings() {
        assertEquals("", Json.fromJson("\"\""));
        assertEquals("abc", Json.fromJson("\"abc\""));
        assertEquals("a\"/\\\b\f\n\r\tz", Json.fromJson("\"a\\\"\\/\\\\\\b\\f\\n\\r\\tz\""));
    }

    @Test
    public void parsesUnicodeEscapes() {
        assertEquals("\u00e9\u00e9x", Json.fromJson("\"\\u00e9\\u00E9x\""));
        // Invalid hexadecimal digits are kept as text.
        assertEquals("\\uG/g:", Json.fromJson("\"\\uG/g:\""));
    }

    @Test
    public void parsesArrays() {
        assertEquals(Collections.emptyList(), Json.fromJson("[]"));
        assertEquals(Collections.emptyList(), Json.fromJson("[ ]"));
        assertEquals(Arrays.asList(1L, "a", null, Collections.singletonList(true)),
                Json.fromJson("[ 1 , \"a\", null, [true] ]"));
    }

    @Test
    public void parsesObjects() {
        assertEquals(Collections.emptyMap(), Json.fromJson("{}"));
        assertEquals(Collections.emptyMap(), Json.fromJson("{ }"));
        assertEquals(map("a", 1L, "b", map("c", false)),
                Json.fromJson("{ \"a\" : 1 , \"b\" : { \"c\" : false } }"));
        assertEquals(map("a", 2L), Json.fromJson("{\"a\":1,\"a\":2}"));
    }

    @Test
    public void roundTrip() {
        Map<String, Object> value = map("text", "\"\u2028\n\u0001\u0436", "list", Arrays.asList(1L, 2.5, null),
                "empty", new ArrayList<>(), "object", map("x", true));
        for (Step step : Step.values()) {
            assertEquals(value, Json.fromJson(Json.toJson(value, step)));
        }
    }

    /* ---------- parse errors ---------- */

    @Test
    public void reportsErrorPosition() {
        assertPosition("x", "Expected value", 0, 1, 0);
        assertPosition("1 2", "Unexpected character", 2, 1, 2);
        assertPosition("[1,\nx]", "Expected value", 4, 2, 0);
        assertPosition("[1", "Unexpected end of input", 2, 1, 1);
        assertPosition("", "Unexpected end of input", 0, 1, -1);
    }

    @Test
    public void rejectsInvalidLiterals() {
        assertError("nxll", "Expected 'u'");
        assertError("trux", "Expected 'e'");
        assertError("falsx", "Expected 'e'");
        assertError("nul", "Unexpected end of input");
    }

    @Test
    public void rejectsInvalidNumbers() {
        assertError("-x", "Expected digit");
        assertError("1.x", "Expected digit");
        assertError("1ex", "Expected digit");
        assertError("-", "Unexpected end of input");
        assertError("01", "Unexpected character");
    }

    @Test
    public void rejectsInvalidStrings() {
        assertError("\"a\tb\"", "Expected valid string character");
        assertError("\"\\x\"", "Expected valid escape sequence");
        assertError("\"abc", "Unexpected end of input");
        assertError("\"\\u12", "Unexpected end of input");
    }

    @Test
    public void rejectsInvalidStructures() {
        assertError("[1 2]", "Expected ',' or ']'");
        assertError("[1,]", "Expected value");
        assertError("{1:2}", "Expected name");
        assertError("{\"a\" 1}", "Expected ':'");
        assertError("{\"a\":1 2}", "Expected ',' or '}'");
    }

    @Test
    public void limitsDepth() {
        assertEquals(Collections.singletonList(1L), Json.fromJson("[1]", 1));
        ParseException array = assertThrows(ParseException.class, () -> Json.fromJson("[[1]]", 1));
        assertTrue(array.getMessage().startsWith("Maximum depth exceeded"));
        assertEquals(map("a", 1L), Json.fromJsonMap("{\"a\":1}", 1));
        assertThrows(ParseException.class, () -> Json.fromJsonMap("{\"a\":{\"b\":1}}", 1));
    }

    /* ---------- formatJson and fromJsonMap ---------- */

    @Test
    public void formatsJson() {
        assertEquals("{\n  \"a\": 1\n}", Json.formatJson("{\"a\":1}"));
        assertEquals("[\n  1\n]", Json.formatJson("[1]"));
        assertEquals("{\"a\":[1,2]}", Json.formatJson("{ \"a\" : [ 1, 2 ] }", Step.COMPACT));
        assertEquals("[1,2]", Json.formatJson("[ 1, 2 ]", Step.COMPACT));
        assertEquals("null", Json.formatJson("null"));
    }

    @Test
    public void parsesToMap() {
        assertEquals(map("a", 1L), Json.fromJsonMap("{\"a\":1}"));
        assertEquals(map("value", Collections.singletonList(1L)), Json.fromJsonMap("[1]"));
        assertEquals(map("value", null), Json.fromJsonMap("null"));
        assertEquals(map("value", "x"), Json.fromJsonMap("\"x\"", 5));
    }
}
