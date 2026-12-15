package dev.contacttransfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Immutable data and summaries used by selected raw-contact deletion. */
final class ContactDeletionSupport {
    private ContactDeletionSupport() {
    }

    static List<ContactRef> snapshot(List<ContactRef> visibleContacts, Set<Long> selectedIds) {
        List<ContactRef> selected = new ArrayList<>();
        for (ContactRef contact : visibleContacts) {
            if (selectedIds.contains(contact.rawContactId)) {
                selected.add(contact);
            }
        }
        return Collections.unmodifiableList(selected);
    }

    static ConfirmationSummary confirmationSummary(List<ContactRef> snapshot) {
        Set<String> labels = new LinkedHashSet<>();
        for (ContactRef contact : snapshot) labels.add(contact.accountLabel);
        return new ConfirmationSummary(snapshot.size(), new ArrayList<>(labels));
    }

    static final class ContactRef {
        final long rawContactId;
        final String accountLabel;

        ContactRef(long rawContactId, String accountLabel) {
            this.rawContactId = rawContactId;
            this.accountLabel = accountLabel == null || accountLabel.trim().isEmpty()
                    ? "Unknown account" : accountLabel;
        }
    }

    static final class ConfirmationSummary {
        final int count;
        final List<String> accountLabels;

        ConfirmationSummary(int count, List<String> accountLabels) {
            this.count = count;
            this.accountLabels = Collections.unmodifiableList(new ArrayList<>(accountLabels));
        }

        String format() {
            StringBuilder result = new StringBuilder();
            result.append("Delete ").append(count).append(count == 1 ? " contact" : " contacts")
                    .append(" from ");
            for (int i = 0; i < accountLabels.size(); i++) {
                if (i > 0) result.append(i == accountLabels.size() - 1 ? " and " : ", ");
                result.append(accountLabels.get(i));
            }
            return result.toString();
        }
    }

    static final class Result {
        private final List<Entry> entries = new ArrayList<>();

        void record(ContactRef contact, boolean succeeded, String error) {
            entries.add(new Entry(contact.rawContactId, contact.accountLabel, succeeded, error));
        }

        int successCount() {
            int count = 0;
            for (Entry entry : entries) if (entry.succeeded) count++;
            return count;
        }

        int failureCount() {
            return entries.size() - successCount();
        }

        String formatStatus() {
            int succeeded = successCount();
            int failed = failureCount();
            StringBuilder result = new StringBuilder("Deleted ").append(succeeded)
                    .append(succeeded == 1 ? " contact" : " contacts");
            if (failed > 0) {
                result.append("; ").append(failed).append(" failed");
                String firstError = null;
                for (Entry entry : entries) {
                    if (!entry.succeeded && entry.error != null && !entry.error.isEmpty()) {
                        firstError = entry.error;
                        break;
                    }
                }
                if (firstError != null) result.append(": ").append(firstError);
            } else {
                result.append('.');
            }
            return result.toString();
        }

        private static final class Entry {
            final long rawContactId;
            final String accountLabel;
            final boolean succeeded;
            final String error;

            Entry(long rawContactId, String accountLabel, boolean succeeded, String error) {
                this.rawContactId = rawContactId;
                this.accountLabel = accountLabel;
                this.succeeded = succeeded;
                this.error = error;
            }
        }
    }
}
