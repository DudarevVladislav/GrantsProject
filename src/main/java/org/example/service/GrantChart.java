package org.example.service;

import org.example.model.GrantRepository;
import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.ChartEncoder;

import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class GrantChart {
    private GrantChart() { }

    public static CategoryChart save(List<GrantRepository.YearAverage> values, Path file) throws IOException {
        CategoryChart chart = new CategoryChartBuilder().width(1000).height(600)
                .title("Среднее количество рабочих мест по фискальным годам")
                .xAxisTitle("Фискальный год").yAxisTitle("Среднее количество рабочих мест")
                .build();
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setYAxisMin(0.0);
        chart.getStyler().setChartBackgroundColor(Color.WHITE);
        chart.getStyler().setSeriesColors(new Color[]{new Color(45, 93, 197)});
        chart.getStyler().setChartTitleFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        chart.getStyler().setAxisTickLabelsFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        chart.addSeries("Рабочие места", values.stream().map(v -> Integer.toString(v.year())).toList(),
                values.stream().map(GrantRepository.YearAverage::jobs).toList());
        try (var output = Files.newOutputStream(file)) {
            ChartEncoder.saveChart(chart, output, "png");
        }
        return chart;
    }
}
