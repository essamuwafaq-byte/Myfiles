package com.essa.sunseticons;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes the packed XML that Android reads from res/xml: a root and a flat list of elements. Plain Java. */
final class BinaryXml {
    private final Map<String, Integer> strings = new LinkedHashMap<>();
    private final List<String[]> items = new ArrayList<>();

    /** An element: its name, then attribute names and values by turns. */
    void add(String... parts) { items.add(parts); }

    private int id(String s) { return strings.computeIfAbsent(s, k -> strings.size()); }

    byte[] bytes(String root) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        start(body, new String[] {root});
        for (String[] i : items) { start(body, i); end(body, i[0]); }
        end(body, root);
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        ByteBuffer at = buffer(strings.size() * 4);
        for (String s : strings.keySet()) {
            at.putInt(text.size());
            ByteBuffer b = buffer(s.length() * 2 + 4).putShort((short) s.length());
            for (char c : s.toCharArray()) b.putChar(c);
            text.write(b.putShort((short) 0).array(), 0, b.capacity());
        }
        while (text.size() % 4 != 0) text.write(0);
        int pool = 28 + at.capacity() + text.size();
        return buffer(8 + pool + body.size()).putShort((short) 3).putShort((short) 8).putInt(8 + pool + body.size())
            .putShort((short) 1).putShort((short) 28).putInt(pool).putInt(strings.size()).putInt(0).putInt(0).putInt(28 + at.capacity()).putInt(0)
            .put(at.array()).put(text.toByteArray()).put(body.toByteArray()).array();
    }

    private void start(ByteArrayOutputStream o, String[] p) {
        int n = (p.length - 1) / 2, size = 36 + 20 * n;
        ByteBuffer b = buffer(size).putShort((short) 0x102).putShort((short) 16).putInt(size).putInt(1).putInt(-1)
            .putInt(-1).putInt(id(p[0])).putShort((short) 20).putShort((short) 20).putShort((short) n).putShort((short) 0).putShort((short) 0).putShort((short) 0);
        for (int i = 1; i < p.length; i += 2) b.putInt(-1).putInt(id(p[i])).putInt(id(p[i + 1])).putShort((short) 8).put((byte) 0).put((byte) 3).putInt(id(p[i + 1]));
        o.write(b.array(), 0, size);
    }

    private void end(ByteArrayOutputStream o, String name) {
        o.write(buffer(24).putShort((short) 0x103).putShort((short) 16).putInt(24).putInt(1).putInt(-1).putInt(-1).putInt(id(name)).array(), 0, 24);
    }

    private static ByteBuffer buffer(int n) { return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN); }
}
