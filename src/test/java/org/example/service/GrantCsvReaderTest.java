package org.example.service;

import org.example.model.Grant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrantCsvReaderTest {
    @TempDir
    Path directory;

    private Path csv(String rows) throws IOException {
        return Files.writeString(directory.resolve("grants.csv"),
                "Компания,Улица,Сумма,Год,Тип,Места\n" + rows);
    }

    @Test
    void readsQuotedCommasAndExactCents() throws Exception {
        Path input = csv("""
                "Кофе, ООО","Улица, 7"," $74,719.28 ",2014,Coffee Shop,24
                """);
        assertEquals(List.of(new Grant("Кофе, ООО", "Улица, 7", 7_471_928L, 2014, "Coffee Shop", 24)),
                GrantCsvReader.read(input));
    }

    @Test
    void keepsMissingJobsAsZeroAndSkipsOnlyPlaceholder() throws Exception {
        Path input = csv("""
                A,Main,$ 1 200.05,2015,Salon,
                B,Main,$0.01,2016,Restaurant,0
                ,,,,,0
                """);
        assertEquals(List.of(new Grant("A", "Main", 120_005L, 2015, "Salon", 0),
                new Grant("B", "Main", 1L, 2016, "Restaurant", 0)), GrantCsvReader.read(input));
    }

    @Test
    void rejectsFractionsOfACentWithRowNumber() throws IOException {
        Path input = csv("A,Main,$1.001,2016,Shop,9");
        IOException error = assertThrows(IOException.class, () -> GrantCsvReader.read(input));
        assertTrue(error.getMessage().contains("CSV 2"));
    }

    @Test
    void rejectsMissingColumns() throws IOException {
        Path input = csv("A,Main,$12,2014,Shop");
        assertThrows(IOException.class, () -> GrantCsvReader.read(input));
    }
}
