package org.example.model;

import org.example.model.GrantRepository.BusinessJobs;
import org.example.model.GrantRepository.YearAverage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrantRepositoryTest {
    private static final long LIMIT = 5_500_000L;
    private static final List<Grant> GRANTS = List.of(
            new Grant("A", "First", LIMIT, 2016, "Restaurant", 20),
            new Grant("B", "First", LIMIT - 1, 2015, "Restaurant", 15),
            new Grant("C", "Second", LIMIT, 2015, "Salon/Barbershop", 30),
            new Grant("D", "Second", LIMIT + 1, 2016, "Salon/Barbershop", 100),
            new Grant("E", "First", 1, 2016, "Salon", 0));

    @TempDir
    Path directory;
    private Path file;
    private GrantRepository repository;

    @BeforeEach
    void setUp() throws SQLException {
        file = directory.resolve("grants.db");
        repository = new GrantRepository(file.toString());
        repository.replaceAll(GRANTS);
    }

    @AfterEach
    void tearDown() throws SQLException {
        repository.close();
    }

    @Test
    void storesUniqueLookupValuesAndThreeForeignKeys() throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement sql = connection.createStatement()) {
            assertEquals(2, count(sql, "streets"));
            assertEquals(2, count(sql, "fiscal_years"));
            assertEquals(3, count(sql, "business_types"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO streets(name) VALUES ('First')"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO fiscal_years(year) VALUES (2016)"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("INSERT INTO business_types(name) VALUES ('Salon')"));
            Map<String, String> keys = new HashMap<>();
            try (ResultSet rs = sql.executeQuery("PRAGMA foreign_key_list(grants)")) {
                while (rs.next()) {
                    keys.put(rs.getString("from"), rs.getString("table") + "." + rs.getString("to"));
                }
            }
            assertEquals(Map.of("street_id", "streets.id", "business_type_id", "business_types.id",
                    "fiscal_year_id", "fiscal_years.id"), keys);
            try (ResultSet rs = sql.executeQuery("PRAGMA foreign_key_check")) {
                assertFalse(rs.next());
            }
        }
        assertEquals(GRANTS, repository.findAll());
    }

    private int count(Statement sql, String table) throws SQLException {
        try (ResultSet rs = sql.executeQuery("SELECT COUNT(*) FROM " + table)) {
            assertTrue(rs.next());
            return rs.getInt(1);
        }
    }

    @Test
    void repeatImportReplacesPreviousRowsWithoutDuplicates() throws SQLException {
        repository.replaceAll(GRANTS);
        assertEquals(GRANTS.size(), repository.count());
        assertEquals(GRANTS, repository.findAll());
        repository.replaceAll(List.of(GRANTS.get(2)));
        assertEquals(List.of(GRANTS.get(2)), repository.findAll());
    }

    @Test
    void failedInsertRollsBackWholeImport() throws SQLException {
        Grant invalid = new Grant(null, "New", 100, 2020, "Other", 1);
        assertThrows(SQLException.class, () -> repository.replaceAll(List.of(GRANTS.get(0), invalid)));
        assertEquals(GRANTS, repository.findAll());
    }

    @Test
    void existingDatabaseOpensReadOnly() throws SQLException {
        try (GrantRepository reader = GrantRepository.openReadOnly(file)) {
            assertEquals(GRANTS, reader.findAll());
            assertThrows(SQLException.class, () -> reader.replaceAll(List.of()));
        }
        Path missing = directory.resolve("missing.db");
        assertThrows(SQLException.class, () -> GrantRepository.openReadOnly(missing));
        assertFalse(Files.exists(missing));
    }

    @Test
    void averagesJobsInYearOrderIncludingZero() throws SQLException {
        assertEquals(List.of(new YearAverage(2015, 22.5), new YearAverage(2016, 40)),
                repository.averageJobsByYear());
    }

    @Test
    void averagesOnlyExactSalonTypeWithoutGrantLimit() throws SQLException {
        assertEquals(55_000.005, repository.averageSalonGrant(), 0.000001);
    }

    @Test
    void singleMaximumIncludesLimitButExcludesOneCentAbove() throws SQLException {
        assertEquals(new BusinessJobs("Salon/Barbershop", 30), repository.maxSingleGrantJobs(LIMIT));
    }

    @Test
    void totalMaximumFiltersBeforeGrouping() throws SQLException {
        assertEquals(new BusinessJobs("Restaurant", 35), repository.maxTotalJobs(LIMIT));
    }
}
