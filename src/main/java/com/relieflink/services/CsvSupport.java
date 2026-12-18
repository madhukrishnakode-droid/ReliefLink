package com.relieflink.services;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

final class CsvSupport {

	private static final DateTimeFormatter CELL_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	private CsvSupport() {
	}

	static void appendRow(StringBuilder sb, Object... cells) {
		for (int i = 0; i < cells.length; i++) {
			if (i > 0) {
				sb.append(',');
			}
			sb.append(formatCsvCell(cells[i]));
		}
		sb.append("\r\n");
	}

	static String formatCsvCell(Object value) {
		if (value == null) {
			return "";
		}
		if (value instanceof Number) {
			return value.toString();
		}
		if (value instanceof LocalDateTime ldt) {
			return ldt.format(CELL_DT_FMT);
		}

		String text = String.valueOf(value);
		String trimmedLeading = text.stripLeading();
		boolean dangerousFormulaPrefix = isFormulaStart(text) || isFormulaStart(trimmedLeading);
		if (dangerousFormulaPrefix) {
			text = "'" + text;
		}

		boolean needsQuotes = dangerousFormulaPrefix
			|| text.contains(",")
			|| text.contains("\"")
			|| text.contains("\n")
			|| text.contains("\r");
		if (needsQuotes) {
			return "\"" + text.replace("\"", "\"\"") + "\"";
		}
		return text;
	}

	private static boolean isFormulaStart(String text) {
		if (text == null || text.isEmpty()) {
			return false;
		}
		char first = text.charAt(0);
		return first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r';
	}
}
