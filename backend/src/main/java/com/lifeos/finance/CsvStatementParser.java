package com.lifeos.finance;

import com.lifeos.finance.domain.TransactionDirection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Parses bank/card CSV statements into normalized preview rows with deterministic row hashes.
 */
@Component
public class CsvStatementParser {

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    );

    public record ParsedRow(
            int rowNumber,
            LocalDate txnDate,
            TransactionDirection direction,
            BigDecimal amount,
            String merchant,
            Map<String, String> rawRow,
            String rowHash
    ) {}

    public record ParseOutcome(List<ParsedRow> rows, List<String> warnings) {}

    public ParseOutcome parse(UUID accountId, byte[] bytes) {
        String content = new String(bytes, StandardCharsets.UTF_8);
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }

        List<List<String>> table = parseCsvTable(content);
        if (table.isEmpty()) {
            return new ParseOutcome(List.of(), List.of("CSV file is empty."));
        }

        List<String> headers = table.get(0);
        int dateIdx = findHeader(headers, "date", "txn date", "transaction date", "value date", "txndate");
        int descIdx = findHeader(headers, "merchant", "description", "narration", "particulars", "payee", "details");
        int amountIdx = findHeader(headers, "amount", "txn amount", "value");
        int debitIdx = findHeader(headers, "debit", "withdrawal", "dr", "outflow");
        int creditIdx = findHeader(headers, "credit", "deposit", "cr", "inflow");
        int dirIdx = findHeader(headers, "direction", "type", "dr/cr");

        List<String> warnings = new ArrayList<>();
        if (dateIdx < 0) {
            warnings.add("Could not detect a Date column (expected Date, Txn Date, or Transaction Date).");
            return new ParseOutcome(List.of(), warnings);
        }
        if (amountIdx < 0 && debitIdx < 0 && creditIdx < 0) {
            warnings.add("Could not detect Amount or Debit/Credit columns.");
            return new ParseOutcome(List.of(), warnings);
        }

        List<ParsedRow> parsed = new ArrayList<>();
        for (int r = 1; r < table.size(); r++) {
            List<String> cols = table.get(r);
            if (cols.stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, String> rawMap = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                String key = headers.get(c).isBlank() ? "col_" + c : headers.get(c);
                rawMap.put(key, c < cols.size() ? cols.get(c).trim() : "");
            }

            LocalDate date = parseDate(getCol(cols, dateIdx));
            if (date == null) {
                warnings.add("Row " + (r + 1) + ": skipped due to unrecognized date '" + getCol(cols, dateIdx) + "'.");
                continue;
            }

            AmountAndDirection amtDir = resolveAmountAndDirection(cols, amountIdx, debitIdx, creditIdx, dirIdx);
            if (amtDir == null || amtDir.amount().compareTo(BigDecimal.ZERO) <= 0) {
                warnings.add("Row " + (r + 1) + ": skipped due to missing or non-positive amount.");
                continue;
            }

            String merchant = descIdx >= 0 ? getCol(cols, descIdx) : "";
            if (merchant.length() > 160) {
                merchant = merchant.substring(0, 160);
            }

            String rowHash = computeHash(accountId, date, amtDir.amount(), amtDir.direction(), merchant);
            parsed.add(new ParsedRow(r + 1, date, amtDir.direction(), amtDir.amount(), merchant, rawMap, rowHash));
        }

        return new ParseOutcome(parsed, warnings);
    }

    private record AmountAndDirection(BigDecimal amount, TransactionDirection direction) {}

    private static AmountAndDirection resolveAmountAndDirection(
            List<String> cols,
            int amountIdx,
            int debitIdx,
            int creditIdx,
            int dirIdx) {
        if (debitIdx >= 0 || creditIdx >= 0) {
            BigDecimal debit = parseMoney(getCol(cols, debitIdx));
            BigDecimal credit = parseMoney(getCol(cols, creditIdx));
            if (credit != null && credit.compareTo(BigDecimal.ZERO) > 0) {
                return new AmountAndDirection(credit, TransactionDirection.INCOME);
            }
            if (debit != null && debit.compareTo(BigDecimal.ZERO) > 0) {
                return new AmountAndDirection(debit, TransactionDirection.EXPENSE);
            }
        }

        if (amountIdx >= 0) {
            BigDecimal rawAmt = parseMoney(getCol(cols, amountIdx));
            if (rawAmt == null || rawAmt.compareTo(BigDecimal.ZERO) == 0) {
                return null;
            }
            TransactionDirection dir = rawAmt.compareTo(BigDecimal.ZERO) < 0
                    ? TransactionDirection.EXPENSE
                    : TransactionDirection.INCOME;
            if (dirIdx >= 0) {
                String dirStr = getCol(cols, dirIdx).trim().toUpperCase(Locale.ROOT);
                if (dirStr.contains("EXPENSE") || dirStr.equals("DR") || dirStr.equals("DEBIT")) {
                    dir = TransactionDirection.EXPENSE;
                } else if (dirStr.contains("INCOME") || dirStr.equals("CR") || dirStr.equals("CREDIT")) {
                    dir = TransactionDirection.INCOME;
                } else if (dirStr.contains("TRANSFER")) {
                    dir = TransactionDirection.TRANSFER;
                }
            }
            return new AmountAndDirection(rawAmt.abs().setScale(2, RoundingMode.HALF_UP), dir);
        }
        return null;
    }

    public static String computeHash(
            UUID accountId,
            LocalDate date,
            BigDecimal amount,
            TransactionDirection direction,
            String merchant) {
        String raw = accountId + "|" + date + "|" + amount.setScale(2, RoundingMode.HALF_UP)
                + "|" + direction.name() + "|" + (merchant == null ? "" : merchant.trim().toLowerCase(Locale.ROOT));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static LocalDate parseDate(String raw) {
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, fmt);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static BigDecimal parseMoney(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String cleaned = raw.replaceAll("[,\\s₹$€£]", "").trim();
        if (cleaned.isEmpty()) return null;
        try {
            return new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static int findHeader(List<String> headers, String... candidates) {
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i).trim().toLowerCase(Locale.ROOT);
            for (String candidate : candidates) {
                if (h.equals(candidate)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String getCol(List<String> cols, int idx) {
        if (idx < 0 || idx >= cols.size()) return "";
        return cols.get(idx).trim();
    }

    private static List<List<String>> parseCsvTable(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                } else if (ch == '\r' || ch == '\n') {
                    if (ch == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(field.toString());
                    field.setLength(0);
                    rows.add(currentRow);
                    currentRow = new ArrayList<>();
                } else {
                    field.append(ch);
                }
            }
        }
        if (field.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(field.toString());
            rows.add(currentRow);
        }
        return rows;
    }
}
