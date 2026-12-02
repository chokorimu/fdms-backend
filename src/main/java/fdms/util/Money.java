package fdms.util;

import java.util.Locale;

public final class Money {

    private Money() {
    }

    public static String rupiah(long value) {
        return "Rp " + String.format(Locale.forLanguageTag("id-ID"), "%,d", value);
    }
}
