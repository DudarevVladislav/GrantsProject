package org.example;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public final class Main {
    private Main() { }

    public static void main(String[] args) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        List<Grant> grants = GrantCsvReader.read(root.resolve("grants.csv"));
        try (GrantRepository repository = new GrantRepository(root.resolve("grants.db").toString())) {
            repository.replaceAll(grants);
            System.out.printf("Загружено записей: %d%n", repository.count());
            System.out.println("Среднее количество рабочих мест по фискальным годам:");
            List<GrantRepository.YearAverage> averages = repository.averageJobsByYear();
            for (GrantRepository.YearAverage value : averages) {
                System.out.printf(Locale.US, "  %d: %.2f%n", value.year(), value.jobs());
            }
            GrantChart.save(averages, root.resolve("chart.png"));
            System.out.printf(Locale.US, "Средний размер гранта для Salon/Barbershop: $%,.2f%n",
                    repository.averageSalonGrant());
            GrantRepository.BusinessJobs single = repository.maxSingleGrantJobs(5_500_000);
            System.out.printf("Максимум рабочих мест в отдельной записи при гранте до $55,000.00: %s (%d)%n",
                    single.businessType(), single.jobs());
            GrantRepository.BusinessJobs total = repository.maxTotalJobs(5_500_000);
            System.out.printf("Максимум рабочих мест по сумме для типа бизнеса при гранте до $55,000.00: %s (%d)%n",
                    total.businessType(), total.jobs());
            System.out.println("Диаграмма сохранена: chart.png");
        }
    }
}
