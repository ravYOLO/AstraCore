package com.astra.core.module.clans;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;

public final class Format {

    private static final DecimalFormat NUMBER = new DecimalFormat("#,##0.##");
    private static final SimpleDateFormat TIME = new SimpleDateFormat("dd.MM HH:mm");

    private Format() {
    }

    public static String number(double v) {
        return NUMBER.format(v);
    }

    public static String time(long millis) {
        return TIME.format(new Date(millis));
    }
}
