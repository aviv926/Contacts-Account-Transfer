package dev.contacttransfer;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** UTF-8 vCard 3.0/4.0 serializer with octet-aware line folding. */
public final class VCardWriter {
    public void write(List<VCardModel.Card> cards, OutputStream output, VCardModel.Version version) throws IOException {
        if (output == null) throw new IOException("No output stream was provided.");
        if (version != VCardModel.Version.V3_0 && version != VCardModel.Version.V4_0)
            throw new IOException("Only vCard 3.0 and 4.0 can be exported.");
        if (cards == null) return;
        for (VCardModel.Card card : cards) {
            writeLine(output, "BEGIN:VCARD");
            writeLine(output, "VERSION:" + version.text);
            if (card != null) for (VCardModel.Property property : card.properties) {
                if (property == null || !property.name.equals("VERSION")) writeProperty(output, property, version);
            }
            writeLine(output, "END:VCARD");
        }
    }

    private static void writeProperty(OutputStream output, VCardModel.Property property,
                                     VCardModel.Version version) throws IOException {
        if (property == null || property.name.isEmpty()) return;
        StringBuilder line = new StringBuilder();
        if (property.group != null && !property.group.isEmpty()) line.append(property.group).append('.');
        line.append(property.name);
        boolean hadType = false;
        boolean hadPref = property.parameters.containsKey("PREF");
        for (Map.Entry<String, List<String>> entry : property.parameters.entrySet()) {
            if (property.name.equals("PHOTO") && entry.getKey().equals("MEDIATYPE")) continue;
            if (entry.getKey().equals("TYPE")) hadType = true;
            if (version == VCardModel.Version.V3_0 && entry.getKey().equals("PREF")) continue;
            if (version == VCardModel.Version.V4_0 && property.name.equals("PHOTO")
                    && entry.getKey().equals("ENCODING")) continue;
            if (entry.getValue().isEmpty()) continue;
            line.append(';').append(entry.getKey()).append('=');
            for (int i = 0; i < entry.getValue().size(); i++) {
                if (i > 0) line.append(',');
                line.append(encodeParameter(entry.getValue().get(i), version));
            }
        }
        if (version == VCardModel.Version.V3_0 && hadPref) {
            if (!hadType) line.append(";TYPE=PREF");
            else line.append(",PREF");
        }
        if (property.name.equals("PHOTO") && property.binaryValue != null) {
            byte[] bytes = property.binaryValue;
            String encoded = VCardBase64.encode(bytes);
            if (version == VCardModel.Version.V3_0) {
                if (!property.parameters.containsKey("ENCODING")) line.append(";ENCODING=b");
                String type = photoSubtype(property);
                if (!type.isEmpty() && !property.parameters.containsKey("TYPE")) line.append(";TYPE=").append(type);
                line.append(':').append(encoded);
            } else {
                String mediaType = photoMediaType(property);
                line.append(":data:").append(mediaType).append(";base64,").append(encoded);
            }
            writeLine(output, line.toString());
            return;
        }
        line.append(':').append(encodeValue(property, version));
        writeLine(output, line.toString());
    }

    private static String encodeValue(VCardModel.Property property, VCardModel.Version version) {
        if (property.name.equals("CATEGORIES") && !property.listValues.isEmpty()) {
            StringBuilder value = new StringBuilder();
            for (int i = 0; i < property.listValues.size(); i++) {
                if (i > 0) value.append(',');
                value.append(escapeText(property.listValues.get(i), version));
            }
            return value.toString();
        }
        if (!property.components.isEmpty()) {
            StringBuilder value = new StringBuilder();
            for (int i = 0; i < property.components.size(); i++) {
                if (i > 0) value.append(';');
                value.append(escapeText(property.components.get(i), version));
            }
            return value.toString();
        }
        return escapeText(property.value == null ? "" : property.value, version);
    }

    private static String escapeText(String value, VCardModel.Version version) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\') out.append("\\\\");
            else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < value.length() && value.charAt(i + 1) == '\n') i++;
                out.append("\\n");
            } else if (c == ';' || c == ',') out.append('\\').append(c);
            else out.append(c);
        }
        return out.toString();
    }

    private static String encodeParameter(String value, VCardModel.Version version) throws IOException {
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0)
            throw new IOException("vCard parameter values cannot contain line breaks.");
        if (version == VCardModel.Version.V4_0) {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '^') out.append("^^");
                else if (c == '\n' || c == '\r') out.append("^n");
                else if (c == '"') out.append("^'");
                else out.append(c);
            }
            String encoded = out.toString();
            return encoded.matches(".*[,;:].*") ? "\"" + encoded + "\"" : encoded;
        }
        if (value.matches("[A-Za-z0-9._+-]+")) return value;
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String photoSubtype(VCardModel.Property property) {
        String type = property.firstParameter("TYPE");
        if (type == null) {
            String media = property.firstParameter("MEDIATYPE");
            if (media != null && media.contains("/")) type = media.substring(media.indexOf('/') + 1);
        }
        return type == null ? "" : type.toUpperCase(Locale.ROOT);
    }

    private static String photoMediaType(VCardModel.Property property) {
        String media = property.firstParameter("MEDIATYPE");
        if (media != null && media.contains("/")) return media;
        String type = property.firstParameter("TYPE");
        if (type == null || type.isEmpty()) return "application/octet-stream";
        type = type.toLowerCase(Locale.ROOT);
        if (type.equals("jpg")) type = "jpeg";
        return "image/" + type;
    }

    /** Fold each physical line at 75 UTF-8 octets without splitting a Unicode code point. */
    private static void writeLine(OutputStream output, String line) throws IOException {
        int bytesOnLine = 0;
        for (int offset = 0; offset < line.length();) {
            int cp = line.codePointAt(offset);
            String chunk = new String(Character.toChars(cp));
            byte[] encoded = chunk.getBytes(StandardCharsets.UTF_8);
            if (bytesOnLine + encoded.length > 75) {
                output.write('\r'); output.write('\n'); output.write(' ');
                bytesOnLine = 1;
            }
            output.write(encoded);
            bytesOnLine += encoded.length;
            offset += Character.charCount(cp);
        }
        output.write('\r'); output.write('\n');
    }
}
