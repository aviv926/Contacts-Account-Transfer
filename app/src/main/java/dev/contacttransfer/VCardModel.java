package dev.contacttransfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Android-neutral value objects for the supported portion of vCard. */
public final class VCardModel {
    private VCardModel() { }

    public enum Version {
        V2_1("2.1"), V3_0("3.0"), V4_0("4.0");
        public final String text;
        Version(String text) { this.text = text; }
        public static Version fromText(String text) {
            if ("4.0".equals(text)) return V4_0;
            if ("3.0".equals(text)) return V3_0;
            if ("2.1".equals(text)) return V2_1;
            return null;
        }
    }

    public static final class Card {
        public final Version version;
        public final List<Property> properties;
        public Card(Version version, List<Property> properties) {
            this.version = version == null ? Version.V3_0 : version;
            this.properties = immutable(properties);
        }
        public List<Property> properties(String name) {
            List<Property> found = new ArrayList<>();
            for (Property property : properties) if (property.name.equalsIgnoreCase(name)) found.add(property);
            return Collections.unmodifiableList(found);
        }
    }

    /** One parsed or generated content line. Parameter keys and property names are case-insensitive. */
    public static final class Property {
        public final String group;
        public final String name;
        public final Map<String, List<String>> parameters;
        /** Decoded value, retaining structural separators. */
        public final String value;
        /** Decoded components split at unescaped structural semicolons. */
        public final List<String> components;
        /** Decoded members of vCard text-list properties such as CATEGORIES. */
        public final List<String> listValues;
        /** Exact decoded bytes for a binary PHOTO, otherwise null. */
        public final byte[] binaryValue;

        public Property(String group, String name, Map<String, List<String>> parameters,
                        String value, List<String> components, byte[] binaryValue) {
            this(group, name, parameters, value, components, null, binaryValue);
        }
        public Property(String group, String name, Map<String, List<String>> parameters,
                        String value, List<String> components, List<String> listValues, byte[] binaryValue) {
            this.group = group;
            this.name = name == null ? "" : name.toUpperCase(java.util.Locale.ROOT);
            LinkedHashMap<String, List<String>> copy = new LinkedHashMap<>();
            if (parameters != null) for (Map.Entry<String, List<String>> entry : parameters.entrySet()) {
                copy.put(entry.getKey().toUpperCase(java.util.Locale.ROOT), immutable(entry.getValue()));
            }
            this.parameters = Collections.unmodifiableMap(copy);
            this.value = value;
            this.components = immutable(components);
            this.listValues = immutable(listValues);
            this.binaryValue = binaryValue == null ? null : binaryValue.clone();
        }
        public List<String> parameterValues(String name) {
            List<String> values = parameters.get(name.toUpperCase(java.util.Locale.ROOT));
            return values == null ? Collections.<String>emptyList() : values;
        }
        public String firstParameter(String name) {
            List<String> values = parameterValues(name);
            return values.isEmpty() ? null : values.get(0);
        }
    }

    /** MIME type and Android Data row column values used by the mapping layer. */
    public static final class DataRow {
        public final String mimeType;
        public final Map<String, Object> values;
        public DataRow(String mimeType, Map<String, ?> values) {
            this.mimeType = mimeType;
            this.values = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(values));
        }
    }

    public static final class ParseError {
        public final int cardIndex;
        public final String description;
        public ParseError(int cardIndex, String description) {
            this.cardIndex = cardIndex;
            this.description = description;
        }
    }

    public static final class ParseResult {
        public final List<Card> cards;
        public final List<ParseError> errors;
        public ParseResult(List<Card> cards, List<ParseError> errors) {
            this.cards = immutable(cards);
            this.errors = immutable(errors);
        }
    }

    private static <T> List<T> immutable(List<T> values) {
        return Collections.unmodifiableList(values == null ? new ArrayList<T>() : new ArrayList<T>(values));
    }
}
