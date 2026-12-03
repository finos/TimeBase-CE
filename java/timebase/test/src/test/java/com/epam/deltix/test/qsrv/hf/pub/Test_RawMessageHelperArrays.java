package com.epam.deltix.test.qsrv.hf.pub;

import com.epam.deltix.qsrv.hf.pub.RawMessage;
import com.epam.deltix.qsrv.hf.pub.md.*;
import com.epam.deltix.qsrv.hf.tickdb.pub.RawMessageHelper;
import com.epam.deltix.util.JUnitCategories;
import org.junit.Test;
import org.junit.experimental.categories.Category;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Array fields written through {@link RawMessageHelper}: every declared element must be encoded,
 * including nullable NaN elements, and fields following the array must stay readable.
 */
@Category(JUnitCategories.TickDBCodecs.class)
public class Test_RawMessageHelperArrays {

    private static RecordClassDescriptor createDescriptor() {
        DataField[] fields = new DataField[]{
                new NonStaticDataField("values", "values",
                        new ArrayDataType(true, new FloatDataType(FloatDataType.ENCODING_FIXED_DOUBLE, true))),
                new NonStaticDataField("after", "after", new VarcharDataType("UTF8", true, true))
        };
        return new RecordClassDescriptor("ArrayHolder", "ArrayHolder", false, null, fields);
    }

    @Test
    public void nullableNaNElementIsWrittenAsElement() {
        RawMessageHelper helper = new RawMessageHelper();
        RawMessage msg = new RawMessage();
        msg.type = createDescriptor();
        msg.setSymbol("USD");

        Map<String, Object> values = new HashMap<>();
        values.put("values", new Object[]{1.5, Double.NaN, 3.0});
        values.put("after", "tail");
        helper.setValues(msg, values);

        Map<String, Object> read = helper.getValues(msg);
        Object[] array = (Object[]) read.get("values");

        assertEquals(3, array.length);
        assertEquals(1.5, (Double) array[0], 0);
        assertTrue(array[1] == null || Double.isNaN((Double) array[1]));
        assertEquals(3.0, (Double) array[2], 0);
        assertEquals("tail", read.get("after").toString());
    }

    @Test
    public void arrayFilterMatchesDecodedArray() {
        RawMessageHelper helper = new RawMessageHelper();
        RawMessage msg = new RawMessage();
        msg.type = createDescriptor();
        msg.setSymbol("USD");

        Map<String, Object> values = new HashMap<>();
        values.put("values", new Object[]{1.5, 2.0});
        values.put("after", "tail");
        helper.setValues(msg, values);

        Map<String, java.util.List<String>> hit = new HashMap<>();
        hit.put("values", java.util.Collections.singletonList("[1.5, 2.0]"));
        Map<String, java.util.List<String>> miss = new HashMap<>();
        miss.put("values", java.util.Collections.singletonList("[1.5, 3.0]"));

        assertTrue(helper.isAccepted(msg, hit));
        assertFalse(helper.isAccepted(msg, miss));
    }

    @Test
    public void parseIntegerArrayKeepsElementType() {
        DataType type = new ArrayDataType(true, new IntegerDataType(IntegerDataType.ENCODING_INT32, true));
        Object[] parsed = (Object[]) RawMessageHelper.parseValue(type, "[1, 2, null]");

        assertArrayEquals(new Object[]{1, 2, null}, parsed);
        assertEquals(0, ((Object[]) RawMessageHelper.parseValue(type, "[]")).length);
    }

    @Test
    public void parseObjectHasMeaningfulError() {
        DataType type = new ClassDataType(true, createDescriptor());
        try {
            RawMessageHelper.parseValue(type, "x");
            fail();
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("Object values"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void objectArrayElementsAreWritten() {
        RecordClassDescriptor inner = new RecordClassDescriptor("Inner", "Inner", false, null,
                new NonStaticDataField("name", "name", new VarcharDataType("UTF8", true, true)));
        RecordClassDescriptor outer = new RecordClassDescriptor("Outer", "Outer", false, null,
                new NonStaticDataField("items", "items", new ArrayDataType(true, new ClassDataType(true, inner))),
                new NonStaticDataField("after", "after", new VarcharDataType("UTF8", true, true)));

        RawMessageHelper helper = new RawMessageHelper();
        RawMessage msg = new RawMessage();
        msg.type = outer;
        msg.setSymbol("USD");

        Map<String, Object> first = new HashMap<>();
        first.put("name", "a");
        Map<String, Object> second = new HashMap<>();
        second.put("name", "b");

        Map<String, Object> values = new HashMap<>();
        values.put("items", new Object[]{first, null, second});
        values.put("after", "tail");
        helper.setValues(msg, values);

        Map<String, Object> read = helper.getValues(msg);
        Object[] items = (Object[]) read.get("items");

        assertEquals(3, items.length);
        assertEquals("a", ((Map<String, Object>) items[0]).get("name").toString());
        assertNull(items[1]);
        assertEquals("b", ((Map<String, Object>) items[2]).get("name").toString());
        assertEquals("tail", read.get("after").toString());
    }
}
