package org.example.controller;

import org.example.model.Grant;
import org.example.model.GrantRepository;
import org.example.model.GrantRepository.BusinessJobs;
import org.example.model.GrantRepository.YearAverage;
import org.example.service.GrantChart;
import org.example.service.GrantCsvReader;
import org.example.view.GrantView;
import org.knowm.xchart.CategoryChart;

import javax.swing.SwingWorker;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public final class GrantController {
    private static final long LIMIT_CENTS = 5_500_000L;
    private final GrantView view;
    private final Path database;
    private final Path chartFile;

    public GrantController(GrantView view, Path directory) {
        this.view = view;
        database = directory.resolve("grants.db");
        chartFile = directory.resolve("chart.png");
        view.onCsv(() -> view.chooseCsv(directory).ifPresent(this::importCsv));
        view.onDatabase(() -> run("Чтение базы…", this::loadDatabase,
                rows -> view.showGrants(rows, "grants.db")));
        view.onResults(() -> run("Расчёт показателей…", this::analyze,
                report -> view.showResults(report.years(), report.salon(), report.single(),
                        report.total(), report.chart())));
    }

    private void importCsv(Path file) {
        run("Загрузка CSV…", () -> {
            List<Grant> grants = GrantCsvReader.read(file);
            if (grants.isEmpty()) {
                throw new IOException("В выбранном файле нет данных о грантах.");
            }
            try (GrantRepository repository = new GrantRepository(database.toString())) {
                repository.replaceAll(grants);
            }
            return grants;
        }, rows -> view.showGrants(rows, file.getFileName().toString()));
    }

    private List<Grant> loadDatabase() throws IOException, SQLException {
        if (!Files.isRegularFile(database)) {
            throw new IOException("Файл grants.db не найден. Сначала загрузите CSV.");
        }
        try (GrantRepository repository = GrantRepository.openReadOnly(database)) {
            return repository.findAll();
        }
    }

    private Report analyze() throws SQLException, IOException {
        try (GrantRepository repository = GrantRepository.openReadOnly(database)) {
            List<YearAverage> years = repository.averageJobsByYear();
            if (years.isEmpty()) {
                throw new IOException("В базе нет данных для анализа.");
            }
            Optional<Double> salon = query(repository::averageSalonGrant);
            Optional<BusinessJobs> single = query(() -> repository.maxSingleGrantJobs(LIMIT_CENTS));
            Optional<BusinessJobs> total = query(() -> repository.maxTotalJobs(LIMIT_CENTS));
            return new Report(years, salon, single, total, GrantChart.save(years, chartFile));
        }
    }

    private static <T> Optional<T> query(SqlQuery<T> query) throws SQLException {
        try {
            return Optional.of(query.execute());
        } catch (GrantRepository.NoDataException e) {
            return Optional.empty();
        }
    }

    private <T> void run(String message, Callable<T> task, Consumer<T> onSuccess) {
        view.setBusy(true, message);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                view.setBusy(false, "");
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException e) {
                    view.showError(e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    view.showError("Операция прервана.");
                }
            }
        }.execute();
    }

    @FunctionalInterface
    private interface SqlQuery<T> {
        T execute() throws SQLException;
    }

    private record Report(List<YearAverage> years, Optional<Double> salon,
                          Optional<BusinessJobs> single, Optional<BusinessJobs> total, CategoryChart chart) { }
}
