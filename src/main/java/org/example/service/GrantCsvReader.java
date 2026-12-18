package org.example.service;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import org.example.model.Grant;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class GrantCsvReader {
    private GrantCsvReader() { }

    public static List<Grant> read(Path file) throws IOException, CsvValidationException {
        List<Grant> grants = new ArrayList<>();
        try (CSVReader reader = new CSVReader(Files.newBufferedReader(file, StandardCharsets.UTF_8))) {
            String[] header = reader.readNext();
            if (header == null || header.length != 6) {
                throw new IOException("Ожидалось шесть столбцов CSV");
            }
            String[] row;
            int line = 1;
            while ((row = reader.readNext()) != null) {
                line++;
                if (row.length != 6) {
                    throw new IOException("Неверное число столбцов в строке " + line);
                }
                if (isFinalEmptyRow(row)) {
                    continue;
                }
                try {
                    String company = required(row[0], "компания");
                    String street = required(row[1], "улица");
                    String amount = required(row[2], "сумма гранта")
                            .replace("$", "").replace(",", "").replace(" ", "");
                    long cents = new BigDecimal(amount).movePointRight(2).longValueExact();
                    int year = Integer.parseInt(required(row[3], "фискальный год"));
                    String type = required(row[4], "тип бизнеса");
                    int jobs = row[5].isBlank() ? 0 : Integer.parseInt(row[5].trim());
                    grants.add(new Grant(company, street, cents, year, type, jobs));
                } catch (RuntimeException e) {
                    throw new IOException("Ошибка в строке CSV " + line + ": " + e.getMessage(), e);
                }
            }
        }
        return grants;
    }

    private static String required(String value, String field) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("Пустое поле: " + field);
        }
        return value.trim();
    }

    private static boolean isFinalEmptyRow(String[] row) {
        for (int i = 0; i < 5; i++) {
            if (!row[i].isBlank()) {
                return false;
            }
        }
        return row[5].trim().equals("0");
    }
}
