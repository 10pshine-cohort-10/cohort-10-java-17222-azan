package com.tenpearls.contactmanagement.services;

import com.tenpearls.contactmanagement.model.Contact;
import com.tenpearls.contactmanagement.model.ContactEmail;
import com.tenpearls.contactmanagement.model.ContactPhone;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class ContactCsvService {

    public static final String CSV_HEADER = "firstName,lastName,name,title,email,phone,emails,phones,address";
    private static final Pattern SAFE_PHONE_PATTERN = Pattern.compile("^\\+?[0-9][0-9 ()\\-]*$");

    public String exportContactsToCsv(List<Contact> contacts) {
        StringBuilder sb = new StringBuilder();
        sb.append(CSV_HEADER).append("\r\n");

        for (Contact contact : contacts) {
            if (contact == null) continue;
            String encodedEmails = encodeEmails(contact.getEmails());
            String encodedPhones = encodePhones(contact.getPhones());

            sb.append(escapeCsvField(contact.getFirstName())).append(',')
              .append(escapeCsvField(contact.getLastName())).append(',')
              .append(escapeCsvField(contact.getName())).append(',')
              .append(escapeCsvField(contact.getTitle())).append(',')
              .append(escapeCsvField(contact.getEmail())).append(',')
              .append(escapeCsvField(contact.getPhone())).append(',')
              .append(escapeCsvField(encodedEmails)).append(',')
              .append(escapeCsvField(encodedPhones)).append(',')
              .append(escapeCsvField(contact.getAddress()))
              .append("\r\n");
        }

        return sb.toString();
    }

    public List<ParsedCsvRow> parseContactsCsv(String csvContent, int maxRows) {
        if (csvContent == null) {
            throw new IllegalArgumentException("CSV file is empty");
        }
        String content = csvContent;
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }

        List<List<String>> allRows = parseRfc4180Rows(content, maxRows + 1);
        if (allRows.isEmpty()) {
            throw new IllegalArgumentException("CSV file is empty");
        }

        List<String> headerRow = allRows.get(0);
        Map<String, Integer> headerIndex = new HashMap<>();
        for (int i = 0; i < headerRow.size(); i++) {
            String normalized = normalizeHeader(headerRow.get(i));
            if (!normalized.isEmpty()) {
                headerIndex.putIfAbsent(normalized, i);
            }
        }

        boolean hasNameColumn = headerIndex.containsKey("name")
                || headerIndex.containsKey("fullname")
                || headerIndex.containsKey("firstname")
                || headerIndex.containsKey("lastname");
        boolean hasPhoneColumn = headerIndex.containsKey("phone")
                || headerIndex.containsKey("phones")
                || headerIndex.containsKey("phonenumber");

        if (!hasNameColumn || !hasPhoneColumn) {
            throw new IllegalArgumentException("CSV header must include name/firstName and phone columns");
        }

        List<ParsedCsvRow> result = new ArrayList<>();
        for (int i = 1; i < allRows.size(); i++) {
            List<String> row = allRows.get(i);
            if (isRowBlank(row)) {
                continue;
            }
            if (result.size() >= maxRows) {
                throw new IllegalArgumentException("CSV file exceeds the maximum allowed " + maxRows + " rows");
            }

            int csvRowNumber = i + 1;
            Contact contact = new Contact();
            contact.setFirstName(getCell(row, headerIndex, "firstname"));
            contact.setLastName(getCell(row, headerIndex, "lastname"));
            String nameVal = getCell(row, headerIndex, "name");
            if (nameVal == null) {
                nameVal = getCell(row, headerIndex, "fullname");
            }
            contact.setName(nameVal);
            contact.setTitle(getCell(row, headerIndex, "title"));
            contact.setEmail(getCell(row, headerIndex, "email"));
            String phoneVal = getCell(row, headerIndex, "phone");
            if (phoneVal == null) {
                phoneVal = getCell(row, headerIndex, "phonenumber");
            }
            contact.setPhone(phoneVal);
            contact.setAddress(getCell(row, headerIndex, "address"));

            String emailsRaw = getCell(row, headerIndex, "emails");
            if (emailsRaw != null) {
                contact.setEmails(decodeEmails(emailsRaw));
            }
            String phonesRaw = getCell(row, headerIndex, "phones");
            if (phonesRaw != null) {
                contact.setPhones(decodePhones(phonesRaw));
            }

            result.add(new ParsedCsvRow(csvRowNumber, contact));
        }

        return result;
    }

    private String encodeEmails(List<ContactEmail> emails) {
        if (emails == null || emails.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (ContactEmail entry : emails) {
            if (entry == null || entry.getEmail() == null || entry.getEmail().isBlank()) continue;
            if (!sb.isEmpty()) sb.append(';');
            String label = entry.getLabel() != null && !entry.getLabel().isBlank() ? entry.getLabel() : "Personal";
            sb.append(escapePairToken(label)).append(':').append(escapePairToken(entry.getEmail()));
        }
        return sb.toString();
    }

    private String encodePhones(List<ContactPhone> phones) {
        if (phones == null || phones.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (ContactPhone entry : phones) {
            if (entry == null || entry.getPhone() == null || entry.getPhone().isBlank()) continue;
            if (!sb.isEmpty()) sb.append(';');
            String label = entry.getLabel() != null && !entry.getLabel().isBlank() ? entry.getLabel() : "Personal";
            sb.append(escapePairToken(label)).append(':').append(escapePairToken(entry.getPhone()));
        }
        return sb.toString();
    }

    private List<ContactEmail> decodeEmails(String encoded) {
        List<ContactEmail> list = new ArrayList<>();
        for (String token : splitEscaped(encoded, ';')) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            List<String> parts = splitEscaped(trimmed, ':');
            if (parts.size() >= 2) {
                String label = unescapePairToken(parts.get(0)).trim();
                String value = unescapePairToken(String.join(":", parts.subList(1, parts.size()))).trim();
                if (!value.isEmpty()) {
                    list.add(new ContactEmail(label.isEmpty() ? "Personal" : label, value));
                }
            } else {
                list.add(new ContactEmail("Personal", unescapePairToken(trimmed).trim()));
            }
        }
        return list;
    }

    private List<ContactPhone> decodePhones(String encoded) {
        List<ContactPhone> list = new ArrayList<>();
        for (String token : splitEscaped(encoded, ';')) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            List<String> parts = splitEscaped(trimmed, ':');
            if (parts.size() >= 2) {
                String label = unescapePairToken(parts.get(0)).trim();
                String value = unescapePairToken(String.join(":", parts.subList(1, parts.size()))).trim();
                if (!value.isEmpty()) {
                    list.add(new ContactPhone(label.isEmpty() ? "Personal" : label, value));
                }
            } else {
                list.add(new ContactPhone("Personal", unescapePairToken(trimmed).trim()));
            }
        }
        return list;
    }

    private String escapePairToken(String value) {
        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(":", "\\:");
    }

    private String unescapePairToken(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        boolean escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (escaped) {
                sb.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else {
                sb.append(c);
            }
        }
        if (escaped) {
            sb.append('\\');
        }
        return sb.toString();
    }

    private List<String> splitEscaped(String input, char delimiter) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (escaped) {
                current.append('\\').append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == delimiter) {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (escaped) {
            current.append('\\');
        }
        parts.add(current.toString());
        return parts;
    }

    private String escapeCsvField(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = neutralizeFormula(value);
        boolean needsQuotes = sanitized.contains(",")
                || sanitized.contains("\"")
                || sanitized.contains("\n")
                || sanitized.contains("\r");
        if (!needsQuotes) {
            return sanitized;
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }

    private String neutralizeFormula(String value) {
        if (value.isEmpty()) return value;
        char first = value.charAt(0);
        if (first == '=' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        if ((first == '+' || first == '-') && !SAFE_PHONE_PATTERN.matcher(value).matches()) {
            return "'" + value;
        }
        return value;
    }

    private List<List<String>> parseRfc4180Rows(String content, int maxParsedRows) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;

        int i = 0;
        int len = content.length();
        while (i < len) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < len && content.charAt(i + 1) == '"') {
                        currentField.append('"');
                        i += 2;
                        continue;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    currentField.append(c);
                }
            } else {
                if (c == '"') {
                    if (currentField.length() == 0) {
                        inQuotes = true;
                    } else {
                        throw new IllegalArgumentException("Malformed CSV: unexpected quote character");
                    }
                } else if (c == ',') {
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                } else if (c == '\r' || c == '\n') {
                    currentRow.add(currentField.toString());
                    currentField.setLength(0);
                    if (!isRowBlank(currentRow)) {
                        rows.add(currentRow);
                        if (rows.size() > maxParsedRows) {
                            throw new IllegalArgumentException("CSV file exceeds the maximum allowed row count");
                        }
                    }
                    currentRow = new ArrayList<>();
                    if (c == '\r' && i + 1 < len && content.charAt(i + 1) == '\n') {
                        i++;
                    }
                } else {
                    currentField.append(c);
                }
            }
            i++;
        }

        if (inQuotes) {
            throw new IllegalArgumentException("Malformed CSV: unclosed quoted field");
        }

        if (currentField.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(currentField.toString());
            if (!isRowBlank(currentRow)) {
                rows.add(currentRow);
            }
        }

        return rows;
    }

    private boolean isRowBlank(List<String> row) {
        for (String cell : row) {
            if (cell != null && !cell.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String normalizeHeader(String header) {
        if (header == null) return "";
        return header.trim()
                .toLowerCase(Locale.ROOT)
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "");
    }

    private String getCell(List<String> row, Map<String, Integer> headerIndex, String key) {
        Integer idx = headerIndex.get(key);
        if (idx == null || idx >= row.size()) {
            return null;
        }
        String val = row.get(idx);
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record ParsedCsvRow(int rowNumber, Contact contact) {}
}
