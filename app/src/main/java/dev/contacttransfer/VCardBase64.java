package dev.contacttransfer;

/** Small RFC 4648 codec that works on all supported Android API levels. */
final class VCardBase64 {
    private static final char[] ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    private VCardBase64() { }

    static String encode(byte[] bytes) {
        StringBuilder result = new StringBuilder(((bytes.length + 2) / 3) * 4);
        for (int i = 0; i < bytes.length; i += 3) {
            int a = bytes[i] & 255;
            int b = i + 1 < bytes.length ? bytes[i + 1] & 255 : 0;
            int c = i + 2 < bytes.length ? bytes[i + 2] & 255 : 0;
            result.append(ALPHABET[a >>> 2]).append(ALPHABET[((a & 3) << 4) | (b >>> 4)]);
            result.append(i + 1 < bytes.length ? ALPHABET[((b & 15) << 2) | (c >>> 6)] : '=');
            result.append(i + 2 < bytes.length ? ALPHABET[c & 63] : '=');
        }
        return result.toString();
    }

    static byte[] decode(String input) {
        StringBuilder compact = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (!Character.isWhitespace(c)) compact.append(c);
        }
        int length = compact.length();
        if (length == 0) return new byte[0];
        if (length % 4 == 1) throw new IllegalArgumentException("Invalid Base64 length.");
        int padding = 0;
        if (length > 0 && compact.charAt(length - 1) == '=') padding++;
        if (length > 1 && compact.charAt(length - 2) == '=') padding++;
        int usefulLength = length - padding;
        if (padding > 0 && (length % 4 != 0 || (padding == 1 && usefulLength % 4 != 3)
                || (padding == 2 && usefulLength % 4 != 2)))
            throw new IllegalArgumentException("Invalid Base64 padding.");
        ByteArrayBuilder output = new ByteArrayBuilder((length * 3) / 4);
        int accumulator = 0, bits = 0;
        for (int i = 0; i < usefulLength; i++) {
            char c = compact.charAt(i);
            int value = valueOf(c);
            if (value < 0) throw new IllegalArgumentException("Invalid Base64 character.");
            accumulator = (accumulator << 6) | value;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                output.add((byte) (accumulator >> bits));
            }
        }
        for (int i = usefulLength; i < length; i++) if (compact.charAt(i) != '=')
            throw new IllegalArgumentException("Invalid Base64 padding.");
        int remainder = usefulLength % 4;
        if ((remainder == 0 && bits != 0) || (remainder == 2 && bits != 4)
                || (remainder == 3 && bits != 2) || remainder == 1
                || (bits > 0 && (accumulator & ((1 << bits) - 1)) != 0))
            throw new IllegalArgumentException("Invalid Base64 length.");
        return output.toArray();
    }

    private static int valueOf(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '+') return 62;
        if (c == '/') return 63;
        return -1;
    }

    private static final class ByteArrayBuilder {
        private byte[] values;
        private int size;
        ByteArrayBuilder(int capacity) { values = new byte[capacity]; }
        void add(byte value) {
            if (size == values.length) {
                byte[] larger = new byte[Math.max(4, values.length * 2)];
                System.arraycopy(values, 0, larger, 0, size);
                values = larger;
            }
            values[size++] = value;
        }
        byte[] toArray() {
            byte[] result = new byte[size];
            System.arraycopy(values, 0, result, 0, size);
            return result;
        }
    }
}
