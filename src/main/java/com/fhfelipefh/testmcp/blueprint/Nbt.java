package com.fhfelipefh.testmcp.blueprint;

import java.nio.charset.StandardCharsets;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class Nbt {

    private static final int MAX_ARRAY = 8_000_000;
    private static final int MAX_DEPTH = 64;
    private static final int COMPOUND = 10;

    private Nbt() {
    }

    public static Map<String, Object> read(InputStream source) throws IOException {
        BufferedInputStream buffered = new BufferedInputStream(source);
        buffered.mark(2);
        boolean zipped = buffered.read() == 0x1f && buffered.read() == 0x8b;
        buffered.reset();
        try (DataInputStream input = new DataInputStream(zipped ? new GZIPInputStream(buffered) : buffered)) {
            if (input.readByte() != COMPOUND) {
                throw new IOException("Not an NBT file");
            }
            input.readUTF();
            return compound(new Plain(input), 0);
        }
    }

    public static void write(OutputStream target, Map<String, Object> root) throws IOException {
        try (DataOutputStream output = new DataOutputStream(
                new BufferedOutputStream(new GZIPOutputStream(target)))) {
            output.writeByte(COMPOUND);
            output.writeUTF("");
            payload(output, root);
        }
    }

    public static Map<String, Object> readLittleEndian(InputStream source) throws IOException {
        try (DataInputStream raw = new DataInputStream(new BufferedInputStream(source))) {
            Source input = new Swapped(raw);
            if (input.readByte() != COMPOUND) {
                throw new IOException("Not an NBT file");
            }
            input.readUTF();
            return compound(input, 0);
        }
    }

    private static Map<String, Object> compound(Source input, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IOException("NBT too deep");
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for (int type = input.readByte(); type != 0; type = input.readByte()) {
            String name = input.readUTF();
            values.put(name, value(input, type, depth));
        }
        return values;
    }

    private static int length(Source input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > MAX_ARRAY) {
            throw new IOException("NBT array too large");
        }
        return length;
    }

    private static Object value(Source input, int type, int depth) throws IOException {
        return switch (type) {
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7 -> input.bytes(length(input));
            case 8 -> input.readUTF();
            case 9 -> {
                int element = input.readByte();
                int size = length(input);
                List<Object> list = new ArrayList<>();
                for (int index = 0; index < size; index++) {
                    list.add(value(input, element, depth + 1));
                }
                yield list;
            }
            case COMPOUND -> compound(input, depth + 1);
            case 11 -> {
                int[] array = new int[length(input)];
                for (int index = 0; index < array.length; index++) {
                    array[index] = input.readInt();
                }
                yield array;
            }
            case 12 -> {
                long[] array = new long[length(input)];
                for (int index = 0; index < array.length; index++) {
                    array[index] = input.readLong();
                }
                yield array;
            }
            default -> throw new IOException("Unknown NBT tag " + type);
        };
    }

    private static int type(Object value) {
        return switch (value) {
            case Byte ignored -> 1;
            case Short ignored -> 2;
            case Integer ignored -> 3;
            case Long ignored -> 4;
            case Float ignored -> 5;
            case Double ignored -> 6;
            case byte[] ignored -> 7;
            case String ignored -> 8;
            case List<?> ignored -> 9;
            case Map<?, ?> ignored -> COMPOUND;
            case int[] ignored -> 11;
            case long[] ignored -> 12;
            default -> throw new IllegalArgumentException("Unsupported NBT value " + value);
        };
    }

    private static void payload(DataOutputStream output, Object value) throws IOException {
        switch (value) {
            case Byte number -> output.writeByte(number);
            case Short number -> output.writeShort(number);
            case Integer number -> output.writeInt(number);
            case Long number -> output.writeLong(number);
            case Float number -> output.writeFloat(number);
            case Double number -> output.writeDouble(number);
            case byte[] array -> {
                output.writeInt(array.length);
                output.write(array);
            }
            case String text -> output.writeUTF(text);
            case List<?> list -> {
                output.writeByte(list.isEmpty() ? 0 : type(list.getFirst()));
                output.writeInt(list.size());
                for (Object element : list) {
                    payload(output, element);
                }
            }
            case Map<?, ?> map -> {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    output.writeByte(type(entry.getValue()));
                    output.writeUTF((String) entry.getKey());
                    payload(output, entry.getValue());
                }
                output.writeByte(0);
            }
            case int[] array -> {
                output.writeInt(array.length);
                for (int number : array) {
                    output.writeInt(number);
                }
            }
            case long[] array -> {
                output.writeInt(array.length);
                for (long number : array) {
                    output.writeLong(number);
                }
            }
            default -> throw new IllegalArgumentException("Unsupported NBT value " + value);
        }
    }

    private interface Source {

        byte readByte() throws IOException;

        short readShort() throws IOException;

        int readInt() throws IOException;

        long readLong() throws IOException;

        float readFloat() throws IOException;

        double readDouble() throws IOException;

        String readUTF() throws IOException;

        byte[] bytes(int length) throws IOException;
    }

    private record Plain(DataInputStream input) implements Source {

        @Override
        public byte readByte() throws IOException {
            return input.readByte();
        }

        @Override
        public short readShort() throws IOException {
            return input.readShort();
        }

        @Override
        public int readInt() throws IOException {
            return input.readInt();
        }

        @Override
        public long readLong() throws IOException {
            return input.readLong();
        }

        @Override
        public float readFloat() throws IOException {
            return input.readFloat();
        }

        @Override
        public double readDouble() throws IOException {
            return input.readDouble();
        }

        @Override
        public String readUTF() throws IOException {
            return input.readUTF();
        }

        @Override
        public byte[] bytes(int length) throws IOException {
            return input.readNBytes(length);
        }
    }

    private record Swapped(DataInputStream input) implements Source {

        @Override
        public byte readByte() throws IOException {
            return input.readByte();
        }

        @Override
        public short readShort() throws IOException {
            return Short.reverseBytes(input.readShort());
        }

        @Override
        public int readInt() throws IOException {
            return Integer.reverseBytes(input.readInt());
        }

        @Override
        public long readLong() throws IOException {
            return Long.reverseBytes(input.readLong());
        }

        @Override
        public float readFloat() throws IOException {
            return Float.intBitsToFloat(readInt());
        }

        @Override
        public double readDouble() throws IOException {
            return Double.longBitsToDouble(readLong());
        }

        @Override
        public String readUTF() throws IOException {
            return new String(input.readNBytes(readShort() & 0xffff), StandardCharsets.UTF_8);
        }

        @Override
        public byte[] bytes(int length) throws IOException {
            return input.readNBytes(length);
        }
    }
}
