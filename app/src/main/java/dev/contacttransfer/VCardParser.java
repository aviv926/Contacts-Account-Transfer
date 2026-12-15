package dev.contacttransfer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Parser for vCard 2.1, 3.0 and 4.0 content lines. */
public final class VCardParser {
    public VCardModel.ParseResult parse(byte[] input) throws IOException {
        if (input == null) throw new IOException("No vCard input was provided.");
        // Map each input octet to one char until a property's declared charset is known.
        // Content-line separators and syntax are ASCII, so this keeps UTF-8 and legacy
        // single-byte values intact while still letting the parser inspect the headers.
        String text = new String(input, StandardCharsets.ISO_8859_1);
        if (text.startsWith("\u00EF\u00BB\u00BF")) text = text.substring(3);
        List<String> lines = unfold(text);
        List<VCardModel.Card> cards = new ArrayList<>();
        List<VCardModel.ParseError> errors = new ArrayList<>();
        List<String> current = null;
        int cardIndex = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.equalsIgnoreCase("BEGIN:VCARD")) {
                if (current != null) {
                    cardIndex++;
                    errors.add(new VCardModel.ParseError(cardIndex, "A contact began before the previous contact ended."));
                }
                current = new ArrayList<>();
            } else if (trimmed.equalsIgnoreCase("END:VCARD")) {
                if (current == null) continue;
                cardIndex++;
                try { cards.add(parseCard(current)); }
                catch (IllegalArgumentException e) {
                    errors.add(new VCardModel.ParseError(cardIndex, safeDescription(e)));
                }
                current = null;
            } else if (current != null && !trimmed.isEmpty()) {
                current.add(line);
            }
        }
        if (current != null) {
            cardIndex++;
            errors.add(new VCardModel.ParseError(cardIndex, "A contact is missing END:VCARD."));
        }
        return new VCardModel.ParseResult(cards, errors);
    }

    private static String safeDescription(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.trim().isEmpty() ? "The contact contains invalid vCard data." : message;
    }

    private static List<String> unfold(String text) {
        String[] physical = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<String> result = new ArrayList<>();
        StringBuilder line = null;
        for (String part : physical) {
            // Ignore blank separators before unfolding. A blank line between two
            // folded chunks must not detach the continuation from its property.
            if (part.trim().isEmpty()) continue;
            if (line != null && line.length() > 0 && line.charAt(line.length() - 1) == '=' && isQuotedPrintableLine(line.toString())) {
                line.setLength(line.length() - 1);
                line.append(part);
            } else if ((part.startsWith(" ") || part.startsWith("\t")) && line != null) {
                line.append(part.substring(1));
            } else {
                if (line != null) result.add(line.toString());
                line = new StringBuilder(part);
            }
        }
        if (line != null) result.add(line.toString());
        return result;
    }

    private static boolean isQuotedPrintableLine(String line) {
        int colon = findOutsideQuotes(line, ':');
        return colon >= 0 && line.substring(0, colon).toUpperCase(Locale.ROOT).contains("ENCODING=QUOTED-PRINTABLE");
    }

    private static VCardModel.Card parseCard(List<String> lines) {
        VCardModel.Version version = VCardModel.Version.V3_0;
        for (String line : lines) {
            ContentLine parsed = parseHead(line);
            if (parsed.name.equalsIgnoreCase("VERSION")) {
                version = VCardModel.Version.fromText(parsed.value.trim());
                if (version == null) throw new IllegalArgumentException("This contact uses an unsupported vCard version.");
                break;
            }
        }
        List<VCardModel.Property> properties = new ArrayList<>();
        for (String line : lines) properties.add(parseProperty(line, version));
        return new VCardModel.Card(version, properties);
    }

    private static VCardModel.Property parseProperty(String line, VCardModel.Version version) {
        ContentLine content = parseHead(line, version);
        String encoding = upper(content.first("ENCODING"));
        String charsetName = content.first("CHARSET");
        Charset charset = charsetName == null ? StandardCharsets.UTF_8 : safeCharset(charsetName);
        String raw = content.value;
        byte[] photo = null;
        if (content.name.equalsIgnoreCase("PHOTO")) {
            if (raw.regionMatches(true, 0, "data:", 0, 5)) {
                int comma = raw.indexOf(',');
                if (comma < 0 || !raw.substring(0, comma).toLowerCase(Locale.ROOT).contains(";base64"))
                    throw new IllegalArgumentException("A contact has an invalid inline photo.");
                photo = decodeBase64(raw.substring(comma + 1));
                String mediaType = raw.substring(5, raw.indexOf(';') < 0 ? comma : raw.indexOf(';'));
                if (!mediaType.isEmpty() && !content.parameters.containsKey("MEDIATYPE"))
                    content.putParameter("MEDIATYPE", mediaType);
            } else if ("B".equals(encoding) || "BASE64".equals(encoding)) {
                photo = decodeBase64(raw);
            }
        }
        String decoded = decodeText(raw, encoding, charset, version);
        List<String> components = splitStructured(content.name, raw, encoding, charset, version);
        if (photo != null) decoded = null;
        List<String> listValues = content.name.equalsIgnoreCase("CATEGORIES")
                ? splitTextList(raw, encoding, charset, version) : null;
        return new VCardModel.Property(content.group, content.name, content.parameters, decoded, components, listValues, photo);
    }

    private static List<String> splitTextList(String raw, String encoding, Charset charset, VCardModel.Version version) {
        String value = new String(decodeValueBytes(raw, encoding), charset);
        List<String> result = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (version != VCardModel.Version.V2_1 && c == '\\' && !escaped) {
                part.append(c); escaped = true; continue;
            }
            if (c == ',' && !escaped) { result.add(unescape(part.toString(), version)); part.setLength(0); }
            else part.append(c);
            if (escaped) escaped = false;
        }
        result.add(unescape(part.toString(), version));
        return result;
    }

    private static Charset safeCharset(String name) {
        try { return Charset.forName(name.trim().replace("\"", "")); }
        catch (Exception e) { throw new IllegalArgumentException("A contact declares an unsupported text charset."); }
    }

    private static String decodeText(String raw, String encoding, Charset charset, VCardModel.Version version) {
        return unescape(new String(decodeValueBytes(raw, encoding), charset), version);
    }

    private static byte[] decodeValueBytes(String raw, String encoding) {
        if ("QUOTED-PRINTABLE".equals(encoding) || "QP".equals(encoding)) return decodeQuotedPrintable(raw);
        return raw.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static List<String> splitStructured(String name, String raw, String encoding, Charset charset, VCardModel.Version version) {
        if (!isStructuredName(name)) return new ArrayList<>();
        String value = new String(decodeValueBytes(raw, encoding), charset);
        List<String> fields = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (version != VCardModel.Version.V2_1 && c == '\\' && !escaped) {
                part.append(c); escaped = true; continue;
            }
            if (c == ';' && !escaped) { fields.add(unescape(part.toString(), version)); part.setLength(0); }
            else part.append(c);
            if (escaped) escaped = false;
        }
        fields.add(unescape(part.toString(), version));
        return fields;
    }

    private static boolean isStructuredName(String value) {
        String name = value.toUpperCase(Locale.ROOT);
        return name.equals("N") || name.equals("ADR") || name.equals("ORG");
    }

    private static String unescape(String value, VCardModel.Version version) {
        if (version == VCardModel.Version.V2_1) return value;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n' || next == 'N') out.append('\n');
                else out.append(next);
            } else out.append(c);
        }
        return out.toString();
    }

    private static byte[] decodeQuotedPrintable(String value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '=') {
                if (i + 2 >= value.length()) throw new IllegalArgumentException("A contact contains malformed quoted-printable data.");
                int high = Character.digit(value.charAt(i + 1), 16), low = Character.digit(value.charAt(i + 2), 16);
                if (high < 0 || low < 0) throw new IllegalArgumentException("A contact contains malformed quoted-printable data.");
                out.write((high << 4) | low); i += 2; continue;
            }
            out.write((byte) c);
        }
        return out.toByteArray();
    }

    private static byte[] decodeBase64(String value) {
        try { return VCardBase64.decode(value); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("A contact has an invalid inline photo."); }
    }

    private static ContentLine parseHead(String line) { return parseHead(line, VCardModel.Version.V3_0); }

    private static ContentLine parseHead(String line, VCardModel.Version version) {
        int colon = findOutsideQuotes(line, ':');
        if (colon < 0) throw new IllegalArgumentException("A contact contains a malformed property line.");
        String head = line.substring(0, colon);
        ContentLine result = new ContentLine(); result.value = line.substring(colon + 1);
        List<String> tokens = splitOutsideQuotes(head, ';');
        String rawName = tokens.remove(0);
        int dot = rawName.lastIndexOf('.');
        if (dot >= 0) { result.group = rawName.substring(0, dot); rawName = rawName.substring(dot + 1); }
        if (rawName.isEmpty()) throw new IllegalArgumentException("A contact contains a property without a name.");
        result.name = rawName.toUpperCase(Locale.ROOT);
        for (String token : tokens) {
            int equals = token.indexOf('=');
            if (equals < 0) { result.addParameter("TYPE", unquote(token)); continue; }
            String key = token.substring(0, equals).trim().toUpperCase(Locale.ROOT);
            if (key.isEmpty()) throw new IllegalArgumentException("A contact contains an invalid property parameter.");
            for (String value : splitOutsideQuotes(token.substring(equals + 1), ',')) {
                String parameterValue = unquote(value.trim());
                result.addParameter(key, version == VCardModel.Version.V4_0 ? decodeParameter(parameterValue) : parameterValue);
            }
        }
        return result;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"')
            return value.substring(1, value.length() - 1).replace("\\\"", "\"");
        return value;
    }

    private static String decodeParameter(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '^' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n' || next == 'N') result.append('\n');
                else if (next == '^') result.append('^');
                else if (next == '\'') result.append('"');
                else result.append('^').append(next);
            } else result.append(c);
        }
        return result.toString();
    }

    private static int findOutsideQuotes(String value, char delimiter) {
        boolean quoted = false, escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' && !escaped) quoted = !quoted;
            if (c == delimiter && !quoted) return i;
            escaped = c == '\\' && !escaped;
            if (c != '\\') escaped = false;
        }
        return -1;
    }

    private static List<String> splitOutsideQuotes(String value, char delimiter) {
        List<String> result = new ArrayList<>(); int start = 0; boolean quoted = false, escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' && !escaped) quoted = !quoted;
            if (c == delimiter && !quoted) { result.add(value.substring(start, i)); start = i + 1; }
            escaped = c == '\\' && !escaped;
            if (c != '\\') escaped = false;
        }
        result.add(value.substring(start)); return result;
    }

    private static String upper(String value) { return value == null ? "" : value.toUpperCase(Locale.ROOT); }

    private static final class ContentLine {
        String group, name, value;
        final LinkedHashMap<String, List<String>> parameters = new LinkedHashMap<>();
        void addParameter(String key, String value) {
            List<String> values = parameters.get(key);
            if (values == null) { values = new ArrayList<>(); parameters.put(key, values); }
            values.add(value);
        }
        void putParameter(String key, String value) { parameters.put(key, new ArrayList<>(java.util.Collections.singletonList(value))); }
        String first(String key) { List<String> values = parameters.get(key); return values == null || values.isEmpty() ? null : values.get(0); }
    }
}
