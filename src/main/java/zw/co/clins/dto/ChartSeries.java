package zw.co.clins.dto;

import java.util.List;

/** A named chart series of label/value points, ready for a frontend chart library. */
public record ChartSeries(String name, List<Point> points) {

    public record Point(String label, Number value) {
    }
}
