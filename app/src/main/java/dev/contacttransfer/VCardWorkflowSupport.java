package dev.contacttransfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small, Android-free helpers shared by the VCF workflow. */
public final class VCardWorkflowSupport {
    private VCardWorkflowSupport() { }

    public static final class ContactRef {
        public final long rawContactId;
        public final String accountKey;
        public final String displayLabel;
        public ContactRef(long rawContactId, String accountKey, String displayLabel) {
            this.rawContactId = rawContactId;
            this.accountKey = accountKey;
            this.displayLabel = displayLabel;
        }
    }

    public static final class AccountRef {
        public final String accountKey;
        public final String displayLabel;
        public AccountRef(String accountKey, String displayLabel) {
            this.accountKey = accountKey;
            this.displayLabel = displayLabel;
        }
    }

    public static final class ExportOptions {
        public final VCardModel.Version version;
        public final boolean includePhotos;
        public ExportOptions(VCardModel.Version version, boolean includePhotos) {
            this.version = version == null ? VCardModel.Version.V3_0 : version;
            this.includePhotos = includePhotos;
        }
    }

    public static ExportOptions defaultExportOptions() {
        return new ExportOptions(VCardModel.Version.V3_0, true);
    }

    public static List<ContactRef> exportScope(List<ContactRef> items, String accountKey) {
        List<ContactRef> result = new ArrayList<>();
        if (items != null) for (ContactRef item : items)
            if (item != null && (accountKey == null || accountKey.equals(item.accountKey))) result.add(item);
        return Collections.unmodifiableList(result);
    }

    public static List<AccountRef> mergeAccountOptions(List<AccountRef> configured,
                                                        List<AccountRef> withContacts,
                                                        AccountRef localDevice) {
        Map<String, AccountRef> unique = new LinkedHashMap<>();
        merge(unique, configured);
        merge(unique, withContacts);
        if (localDevice != null) unique.putIfAbsent(key(localDevice), localDevice);
        return Collections.unmodifiableList(new ArrayList<>(unique.values()));
    }

    private static void merge(Map<String, AccountRef> into, List<AccountRef> values) {
        if (values != null) for (AccountRef value : values)
            if (value != null) into.putIfAbsent(key(value), value);
    }

    private static String key(AccountRef value) {
        return value.accountKey == null ? "<local>" : value.accountKey;
    }

    public static final class ImportSummary {
        public int successes;
        public int failures;
        public int photoErrors;
        private final Set<String> unmatchedCategories = new LinkedHashSet<>();
        public void recordSuccess(List<String> unmatched) {
            successes++;
            if (unmatched != null) for (String value : unmatched) if (value != null) unmatchedCategories.add(value);
        }
        public void recordFailure() { failures++; }
        public void recordPhotoError() { photoErrors++; }
        public Set<String> unmatchedCategories() { return Collections.unmodifiableSet(unmatchedCategories); }
    }
}
