package example.client.module;

/** Числовая настройка со слайдером. */
public class NumSetting extends Setting {
    public double value;
    public final double min, max, step;

    public NumSetting(String name, double def, double min, double max, double step) {
        super(name);
        this.min = min;
        this.max = max;
        this.step = step;
        set(def);
    }

    public void set(double v) {
        double r = step > 0 ? Math.round(v / step) * step : v;
        value = Math.max(min, Math.min(max, r));
    }

    public String text() {
        return step >= 1 ? String.valueOf(Math.round(value)) : String.format("%.1f", value);
    }
}
