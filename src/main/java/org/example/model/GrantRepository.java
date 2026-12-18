package org.example.model;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class GrantRepository implements AutoCloseable {
    private final Connection connection;

    public GrantRepository(String databaseFile) throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    public static GrantRepository openReadOnly(Path database) throws SQLException {
        return new GrantRepository(database.toUri().toASCIIString() + "?mode=ro");
    }

    public List<Grant> findAll() throws SQLException {
        String sql = """
                SELECT g.company_name, s.name, g.amount_cents, y.year, b.name, g.jobs
                FROM grants g
                JOIN streets s ON s.id = g.street_id
                JOIN fiscal_years y ON y.id = g.fiscal_year_id
                JOIN business_types b ON b.id = g.business_type_id
                ORDER BY g.id
                """;
        List<Grant> grants = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                grants.add(new Grant(result.getString(1), result.getString(2), result.getLong(3),
                        result.getInt(4), result.getString(5), result.getInt(6)));
            }
        }
        return grants;
    }

    public void replaceAll(List<Grant> grants) throws SQLException {
        connection.setAutoCommit(false);
        try {
            prepareTables();
            insertGrants(grants);
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void prepareTables() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS streets (id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS business_types (id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS fiscal_years (id INTEGER PRIMARY KEY, year INTEGER NOT NULL UNIQUE)");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS grants ("
                    + "id INTEGER PRIMARY KEY, company_name TEXT NOT NULL, street_id INTEGER NOT NULL, "
                    + "amount_cents INTEGER NOT NULL, fiscal_year_id INTEGER NOT NULL, "
                    + "business_type_id INTEGER NOT NULL, jobs INTEGER NOT NULL, "
                    + "FOREIGN KEY(street_id) REFERENCES streets(id), "
                    + "FOREIGN KEY(fiscal_year_id) REFERENCES fiscal_years(id), "
                    + "FOREIGN KEY(business_type_id) REFERENCES business_types(id))");
            statement.executeUpdate("DELETE FROM grants");
            statement.executeUpdate("DELETE FROM streets");
            statement.executeUpdate("DELETE FROM business_types");
            statement.executeUpdate("DELETE FROM fiscal_years");
        }
    }

    private void insertGrants(List<Grant> grants) throws SQLException {
        String insertStreet = "INSERT OR IGNORE INTO streets(name) VALUES (?)";
        String insertType = "INSERT OR IGNORE INTO business_types(name) VALUES (?)";
        String insertYear = "INSERT OR IGNORE INTO fiscal_years(year) VALUES (?)";
        String insertGrant = "INSERT INTO grants(company_name, street_id, amount_cents, fiscal_year_id, business_type_id, jobs) "
                + "VALUES (?, (SELECT id FROM streets WHERE name = ?), ?, "
                + "(SELECT id FROM fiscal_years WHERE year = ?), "
                + "(SELECT id FROM business_types WHERE name = ?), ?)";
        try (PreparedStatement street = connection.prepareStatement(insertStreet);
             PreparedStatement type = connection.prepareStatement(insertType);
             PreparedStatement year = connection.prepareStatement(insertYear);
             PreparedStatement grant = connection.prepareStatement(insertGrant)) {
            for (Grant item : grants) {
                street.setString(1, item.street());
                street.executeUpdate();
                type.setString(1, item.businessType());
                type.executeUpdate();
                year.setInt(1, item.fiscalYear());
                year.executeUpdate();
                grant.setString(1, item.company());
                grant.setString(2, item.street());
                grant.setLong(3, item.amountCents());
                grant.setInt(4, item.fiscalYear());
                grant.setString(5, item.businessType());
                grant.setInt(6, item.jobs());
                grant.executeUpdate();
            }
        }
    }

    public int count() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM grants")) {
            result.next();
            return result.getInt(1);
        }
    }

    public List<YearAverage> averageJobsByYear() throws SQLException {
        String sql = "SELECT y.year, AVG(g.jobs) AS average_jobs FROM grants g "
                + "JOIN fiscal_years y ON y.id = g.fiscal_year_id GROUP BY y.year ORDER BY y.year";
        List<YearAverage> values = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                values.add(new YearAverage(result.getInt(1), result.getDouble(2)));
            }
        }
        return values;
    }

    public double averageSalonGrant() throws SQLException {
        String sql = "SELECT AVG(g.amount_cents) / 100.0 FROM grants g "
                + "JOIN business_types b ON b.id = g.business_type_id WHERE b.name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "Salon/Barbershop");
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || result.getObject(1) == null) {
                    throw new NoDataException("Тип бизнеса не найден");
                }
                return result.getDouble(1);
            }
        }
    }

    public BusinessJobs maxSingleGrantJobs(long limitCents) throws SQLException {
        String sql = "SELECT b.name, g.jobs FROM grants g "
                + "JOIN business_types b ON b.id = g.business_type_id "
                + "WHERE g.amount_cents <= ? ORDER BY g.jobs DESC, b.name, g.id LIMIT 1";
        return queryBusinessJobs(sql, limitCents);
    }

    public BusinessJobs maxTotalJobs(long limitCents) throws SQLException {
        String sql = "SELECT b.name, SUM(g.jobs) AS total_jobs FROM grants g "
                + "JOIN business_types b ON b.id = g.business_type_id "
                + "WHERE g.amount_cents <= ? GROUP BY b.id "
                + "ORDER BY total_jobs DESC, b.name LIMIT 1";
        return queryBusinessJobs(sql, limitCents);
    }

    private BusinessJobs queryBusinessJobs(String sql, long limitCents) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, limitCents);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NoDataException("Нет грантов в заданном диапазоне");
                }
                return new BusinessJobs(result.getString(1), result.getLong(2));
            }
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    public static final class NoDataException extends SQLException {
        private NoDataException(String message) {
            super(message, "02000");
        }
    }

    public record YearAverage(int year, double jobs) { }
    public record BusinessJobs(String businessType, long jobs) { }
}
