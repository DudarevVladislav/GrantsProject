package org.example;

import org.knowm.xchart.BitmapEncoder;
import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class GrantChart {
    private GrantChart() { }

    public static void save(List<GrantRepository.YearAverage> values, Path file) throws IOException {
        CategoryChart chart = new CategoryChartBuilder().width(1000).height(600)
                .title("Среднее количество рабочих мест по фискальным годам")
                .xAxisTitle("Фискальный год").yAxisTitle("Среднее количество рабочих мест")
                .build();
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setYAxisMin(0.0);
        chart.addSeries("Рабочие места", values.stream().map(v -> Integer.toString(v.year())).toList(),
                values.stream().map(GrantRepository.YearAverage::jobs).toList());
        BitmapEncoder.saveBitmap(chart, file.toString().replaceFirst("\\.png$", ""), BitmapEncoder.BitmapFormat.PNG);
    }
}
